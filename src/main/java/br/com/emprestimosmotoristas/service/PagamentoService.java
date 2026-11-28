package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Pagamento;
import br.com.emprestimosmotoristas.entity.Usuario;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusPagamento;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.PagamentoRepository;
import br.com.emprestimosmotoristas.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PagamentoService {

    private final PagamentoRepository pagamentoRepository;
    private final EmprestimoRepository emprestimoRepository;
    private final UsuarioRepository usuarioRepository;
    private final CobrancaService cobrancaService;
    private final ComprovanteStorageService comprovanteStorage;

    public List<Pagamento> listarTodos() {
        return pagamentoRepository.findAllByOrderByInformadoEmDesc();
    }

    public List<Pagamento> listarPorEmprestimo(Long emprestimoId) {
        return pagamentoRepository.findAllByEmprestimoIdOrderByInformadoEmDesc(emprestimoId);
    }

    public List<Pagamento> listarPendentes() {
        return pagamentoRepository.findAllByStatusAndConfirmadoEmIsNullOrderByInformadoEmAsc(StatusPagamento.PAGAMENTO);
    }

    public List<Pagamento> listarPorMotorista(Long motoristaId) {
        return pagamentoRepository.findAllByEmprestimoMotoristaIdOrderByInformadoEmDesc(motoristaId);
    }

    public Pagamento buscarPorId(Long id) {
        return pagamentoRepository.findById(id)
                                  .orElseThrow(() -> new RuntimeException("Pagamento não encontrado: " + id));
    }

    /** Quanto ainda pode ser informado (saldo menos pagamentos aguardando confirmação). */
    public BigDecimal saldoDisponivelParaInformar(Emprestimo emprestimo) {
        return emprestimo.getSaldoDevedor()
                         .subtract(cobrancaService.totalPendente(emprestimo.getId()))
                         .max(BigDecimal.ZERO);
    }

    // ── REGISTRAR PAGAMENTO (admin) ───────────────────────────────────────────
    // (comprovante opcional para o admin)
    @Transactional
    public Pagamento registrar(Long emprestimoId, BigDecimal valor, String observacao, MultipartFile comprovante) {
        return registrar(emprestimoId, valor, observacao, null, comprovante);
    }

    /**
     * Registra um pagamento aguardando confirmação.
     * @param motoristaIdDono quando o motorista informa, o id dele — o empréstimo precisa ser dele
     *                        e o COMPROVANTE É OBRIGATÓRIO. null quando é o admin registrando
     *                        (comprovante opcional).
     */
    @Transactional
    public Pagamento registrar(Long emprestimoId, BigDecimal valor, String observacao,
                               Long motoristaIdDono, MultipartFile comprovante) {
        if (emprestimoId == null) {
            throw new RuntimeException("Selecione o empréstimo.");
        }
        Emprestimo emprestimo = buscarEmprestimoEmAberto(emprestimoId);

        // Segurança: motorista só pode informar pagamento do PRÓPRIO empréstimo
        if (motoristaIdDono != null && !emprestimo.getMotorista().getId().equals(motoristaIdDono)) {
            throw new SecurityException("Este empréstimo não pertence a você.");
        }

        if (valor == null || valor.signum() <= 0) {
            throw new RuntimeException("O valor do pagamento precisa ser maior que zero.");
        }
        valor = valor.setScale(2, RoundingMode.HALF_UP);

        BigDecimal disponivel = saldoDisponivelParaInformar(emprestimo);
        if (valor.compareTo(disponivel) > 0) {
            throw new RuntimeException("Valor maior que o saldo em aberto. Máximo permitido agora: R$ "
                                       + disponivel.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
                                       + " (já descontando pagamentos aguardando confirmação).");
        }
        
        // Vencimento antecipado: pelo contrato, o saldo inteiro passa a ser exigido de uma vez.
        // O motorista só pode quitar o total; o admin pode registrar valor parcial (acordo).
        if (motoristaIdDono != null && emprestimo.getStatus() == StatusEmprestimo.VENCIDO
            && valor.compareTo(disponivel) != 0) {
            throw new RuntimeException("Seu empréstimo venceu por inteiro (atraso de mais de "
                                       + emprestimo.getDiasVencimentoAntecipado()
                                       + " dias seguidos). Pelo contrato, só é possível pagar o saldo total de R$ "
                                       + disponivel.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',')
                                       + ". Para negociar outro valor, fale com o administrador.");
        }

        boolean temArquivo = comprovante != null && !comprovante.isEmpty();
        if (motoristaIdDono != null && !temArquivo) {
            throw new RuntimeException("Anexe o comprovante do pagamento (foto ou PDF).");
        }

        Pagamento pagamento = Pagamento.builder()
                                       .emprestimo(emprestimo)
                                       .valor(valor)
                                       .observacao(limpar(observacao))
                                       .status(StatusPagamento.PAGAMENTO)
                                       .informadoEm(cobrancaService.agora())
                                       .build();

        // O arquivo só vai para o disco depois de todas as validações acima
        ComprovanteStorageService.ArquivoSalvo arquivo = null;
        if (temArquivo) {
            arquivo = comprovanteStorage.salvar(comprovante);
            pagamento.setComprovanteArquivo(arquivo.caminhoRelativo());
            pagamento.setComprovanteNome(arquivo.nomeOriginal());
            pagamento.setComprovanteTipo(arquivo.contentType());
            pagamento.setComprovanteTamanho(arquivo.tamanho());
        }

        try {
            return pagamentoRepository.saveAndFlush(pagamento);
        } catch (RuntimeException e) {
            // se o banco falhar, não deixa arquivo "órfão" no disco
            if (arquivo != null) comprovanteStorage.apagarSilenciosamente(arquivo.caminhoRelativo());
            throw e;
        }
    }

    /**
     * Pagamento com comprovante, para download.
     * @param motoristaIdDono null = admin (vê todos); senão só o próprio motorista.
     */
    public Pagamento buscarComComprovante(Long pagamentoId, Long motoristaIdDono) {
        Pagamento p = buscarPorId(pagamentoId);
        if (motoristaIdDono != null && !p.getEmprestimo().getMotorista().getId().equals(motoristaIdDono)) {
            throw new SecurityException("Este comprovante não pertence a você.");
        }
        if (!p.isTemComprovante()) {
            throw new RuntimeException("Este pagamento não tem comprovante anexado.");
        }
        return p;
    }

    // ── CONFIRMAR PAGAMENTO (admin) ───────────────────────────────────────────
    @Transactional
    public void confirmar(Long pagamentoId) {
        Pagamento pagamento = buscarPorId(pagamentoId);

        if (pagamento.getStatus() == StatusPagamento.CANCELAMENTO) {
            throw new RuntimeException("Pagamento cancelado não pode ser confirmado.");
        }
        if (pagamento.getStatus() != StatusPagamento.PAGAMENTO) {
            throw new RuntimeException("Esta movimentação não é um pagamento.");
        }
        if (pagamento.getConfirmadoEm() != null) {
            throw new RuntimeException("Pagamento já foi confirmado.");
        }

        Emprestimo emprestimo = pagamento.getEmprestimo();
        if (emprestimo.getStatus() == StatusEmprestimo.CANCELADO) {
            throw new RuntimeException("O empréstimo deste pagamento foi cancelado.");
        }

        pagamento.setConfirmadoEm(cobrancaService.agora());
        pagamento.setConfirmadoPor(getUsuarioLogado());
        pagamentoRepository.save(pagamento);

        if (emprestimo.isLegado()) {
            confirmarLegado(emprestimo, pagamento);
        } else {
            cobrancaService.recalcular(emprestimo);
        }
    }

    /** Empréstimos antigos (sem parcelas): abate direto do saldo, como antes. */
    private void confirmarLegado(Emprestimo emprestimo, Pagamento pagamento) {
        BigDecimal novoSaldo = emprestimo.getSaldoDevedor().subtract(pagamento.getValor()).max(BigDecimal.ZERO);
        emprestimo.setSaldoDevedor(novoSaldo);
        if (novoSaldo.signum() == 0) {
            emprestimo.setStatus(StatusEmprestimo.QUITADO);
            pagamentoRepository.save(Pagamento.builder()
                                              .emprestimo(emprestimo)
                                              .valor(BigDecimal.ZERO)
                                              .status(StatusPagamento.QUITACAO)
                                              .informadoEm(cobrancaService.agora())
                                              .confirmadoEm(cobrancaService.agora())
                                              .observacao("Empréstimo quitado.")
                                              .build());
        }
        emprestimoRepository.save(emprestimo);
    }

    // ── LANÇAR ACRÉSCIMO/MULTA MANUAL (admin) ────────────────────────────────
    @Transactional
    public void lancarAcrescimo(Long emprestimoId) {
        Emprestimo emprestimo = buscarEmprestimoEmAberto(emprestimoId);
        BigDecimal acrescimo = emprestimo.getAcrescimoPorAtraso();
        if (acrescimo == null || acrescimo.signum() <= 0) {
            throw new RuntimeException("Este empréstimo não tem multa por atraso configurada.");
        }

        if (emprestimo.isLegado()) {
            emprestimo.setSaldoDevedor(emprestimo.getSaldoDevedor().add(acrescimo));
            emprestimo.setStatus(StatusEmprestimo.ATRASADO);
            emprestimoRepository.save(emprestimo);
            pagamentoRepository.save(Pagamento.builder()
                                              .emprestimo(emprestimo)
                                              .valor(acrescimo)
                                              .acrescimo(acrescimo)
                                              .status(StatusPagamento.ACRESCIMO_ATRASO)
                                              .dataReferencia(cobrancaService.hoje())
                                              .informadoEm(cobrancaService.agora())
                                              .confirmadoEm(cobrancaService.agora())
                                              .confirmadoPor(getUsuarioLogado())
                                              .observacao("Acréscimo por atraso lançado manualmente pelo administrador.")
                                              .build());
        } else {
            cobrancaService.lancarMultaManual(emprestimo, acrescimo,
                                              "Multa lançada manualmente pelo administrador.");
        }
    }

    // ── CANCELAR PAGAMENTO (admin) ────────────────────────────────────────────
    @Transactional
    public void cancelar(Long pagamentoId) {
        Pagamento pagamento = buscarPorId(pagamentoId);

        if (!pagamento.isPendente()) {
            throw new RuntimeException("Só é possível cancelar pagamentos aguardando confirmação.");
        }

        pagamento.setStatus(StatusPagamento.CANCELAMENTO);
        pagamentoRepository.save(pagamento);
    }

    /** Cancela todos os pagamentos pendentes de um empréstimo (usado ao cancelar o empréstimo). */
    @Transactional
    public int cancelarPendentesDoEmprestimo(Long emprestimoId, String motivo) {
        List<Pagamento> pendentes = pagamentoRepository
                .findAllByEmprestimoIdAndStatus(emprestimoId, StatusPagamento.PAGAMENTO).stream()
                .filter(Pagamento::isPendente)
                .toList();
        for (Pagamento p : pendentes) {
            p.setStatus(StatusPagamento.CANCELAMENTO);
            p.setObservacao(p.getObservacao() == null ? motivo : p.getObservacao() + " | " + motivo);
        }
        pagamentoRepository.saveAll(pendentes);
        return pendentes.size();
    }

    // ── HELPERS ───────────────────────────────────────────────────────────────
    private Emprestimo buscarEmprestimoEmAberto(Long emprestimoId) {
        Emprestimo emprestimo = emprestimoRepository.findById(emprestimoId)
                                                    .orElseThrow(() -> new RuntimeException("Empréstimo não encontrado."));

        if (emprestimo.getStatus() == StatusEmprestimo.QUITADO) {
            throw new RuntimeException("Este empréstimo já está quitado.");
        }
        if (emprestimo.getStatus() == StatusEmprestimo.CANCELADO) {
            throw new RuntimeException("Este empréstimo foi cancelado.");
        }
        return emprestimo;
    }

    private Usuario getUsuarioLogado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return null;
        return usuarioRepository.findByUsername(auth.getName()).orElse(null);
    }

    private static String limpar(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }
}
