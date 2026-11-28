package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.config.CobrancaProperties;
import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Motorista;
import br.com.emprestimosmotoristas.entity.Parcela;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusParcela;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.MotoristaRepository;
import br.com.emprestimosmotoristas.repository.ParcelaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EmprestimoService {

    private final EmprestimoRepository emprestimoRepository;
    private final MotoristaRepository motoristaRepository;
    private final ParcelaRepository parcelaRepository;
    private final CobrancaService cobrancaService;
    private final PagamentoService pagamentoService;
    private final CobrancaProperties props;
    private final ConfiguracaoService configuracaoService;

    public List<Emprestimo> listarTodos() {
        return emprestimoRepository.findAllByOrderByIdDesc();
    }

    /** Todos os empréstimos do motorista (histórico completo). */
    public List<Emprestimo> listarPorMotorista(Long motoristaId) {
        return emprestimoRepository.findAllByMotoristaIdOrderByIdDesc(motoristaId);
    }

    public List<Emprestimo> listarPorStatus(StatusEmprestimo status) {
        return emprestimoRepository.findAllByStatusInOrderByIdDesc(List.of(status));
    }

    public List<Emprestimo> listarPorStatus(List<StatusEmprestimo> statuses) {
        return emprestimoRepository.findAllByStatusInOrderByIdDesc(statuses);
    }

    public List<Emprestimo> listarEmAberto() {
        return listarPorStatus(CobrancaService.EM_ABERTO);
    }

    public Emprestimo buscarPorId(Long id) {
        return emprestimoRepository.findById(id)
                                   .orElseThrow(() -> new RuntimeException("Empréstimo não encontrado: " + id));
    }

    /** Novo empréstimo com os valores padrão já preenchidos. */
    public Emprestimo novoComPadroes() {
        Emprestimo e = new Emprestimo();
        e.setValorEmprestado(props.getValorEmprestimo());
        e.setValorDiaria(props.getValorParcela());
        e.setQuantidadeParcelas(props.getQuantidadeParcelas());
        e.setAcrescimoPorAtraso(props.getMultaDiaria());
        e.setHorarioLimitePagamento(props.getHorarioLimite());
        e.setDiasVencimentoAntecipado(props.getDiasVencimentoAntecipado());
        e.setChavePixPagamento(configuracaoService.getChavePixPagamento());
        e.setDataInicio(cobrancaService.hoje());
        e.setDataPrimeiraParcela(cobrancaService.hoje().plusDays(1));
        return e;
    }

    /**
     * Cria o empréstimo e gera as parcelas diárias.
     * Usado tanto pelo cadastro direto do admin quanto pela aprovação da ficha.
     */
    @Transactional
    public Emprestimo criar(Emprestimo emprestimo, Long motoristaId) {

        Motorista motorista = motoristaRepository.findById(motoristaId)
                                                 .orElseThrow(() -> new RuntimeException("Motorista não encontrado: " + motoristaId));
        if (!motorista.isAtivo()) {
            throw new RuntimeException("Motorista inativo não pode receber empréstimo.");
        }

        boolean temEmAberto = !emprestimoRepository
                .findAllByMotoristaIdAndStatusIn(motoristaId, CobrancaService.EM_ABERTO)
                .isEmpty();
        if (temEmAberto) {
            throw new RuntimeException("Motorista já possui um empréstimo em aberto.");
        }

        if (emprestimo.getDataPrimeiraParcela() == null || emprestimo.getDataInicio() == null) {
            throw new RuntimeException("Informe a data de liberação e a data da 1ª parcela.");
        }
        if (emprestimo.getDataPrimeiraParcela().isBefore(emprestimo.getDataInicio())) {
            throw new RuntimeException("A 1ª parcela não pode ser antes da data de liberação.");
        }

        emprestimo.setId(null);
        emprestimo.setMotorista(motorista);
        emprestimo.setStatus(StatusEmprestimo.ATIVO);
        emprestimo.setValorEmprestado(emprestimo.getValorEmprestado().setScale(2, RoundingMode.HALF_UP));
        emprestimo.setValorDiaria(emprestimo.getValorDiaria().setScale(2, RoundingMode.HALF_UP));
        emprestimo.setSaldoDevedor(emprestimo.getTotalContrato());
        emprestimo.setDiasAtrasoConsecutivos(0);
        emprestimo.setUltimoDiaProcessado(null);
        if (emprestimo.getChavePixPagamento() == null || emprestimo.getChavePixPagamento().isBlank()) {
            emprestimo.setChavePixPagamento(configuracaoService.getChavePixPagamento());
        }

        Emprestimo salvo = emprestimoRepository.save(emprestimo);
        cobrancaService.gerarParcelas(salvo);
        cobrancaService.recalcular(salvo);
        return salvo;
    }

    @Transactional
    public void cancelar(Long id) {

        Emprestimo emprestimo = buscarPorId(id);

        if (emprestimo.getStatus() == StatusEmprestimo.QUITADO) {
            throw new RuntimeException("Empréstimo quitado não pode ser cancelado.");
        }
        if (emprestimo.getStatus() == StatusEmprestimo.CANCELADO) {
            throw new RuntimeException("Empréstimo já está cancelado.");
        }

        emprestimo.setStatus(StatusEmprestimo.CANCELADO);
        emprestimoRepository.save(emprestimo);

        // Pagamentos aguardando confirmação deixam de ficar "soltos"
        pagamentoService.cancelarPendentesDoEmprestimo(id, "Cancelado junto com o empréstimo.");

        // Parcelas não pagas são canceladas
        List<Parcela> parcelas = parcelaRepository.findAllByEmprestimoIdOrderByNumeroAsc(id);
        for (Parcela p : parcelas) {
            if (p.getStatus() != StatusParcela.PAGA) {
                p.setStatus(StatusParcela.CANCELADA);
            }
        }
        parcelaRepository.saveAll(parcelas);
    }

    /** Percentual pago do contrato (0 a 100), para as barras de progresso. */
    public int percentualPago(Emprestimo e) {
        // total = o que já foi pago (confirmado) + o que ainda falta. Vale para empréstimos novos e antigos.
        BigDecimal pago = cobrancaService.totalPago(e.getId());
        BigDecimal total = pago.add(e.getSaldoDevedor());
        if (total.signum() <= 0) return 0;
        return pago.multiply(BigDecimal.valueOf(100))
                   .divide(total, 0, RoundingMode.DOWN)
                   .min(BigDecimal.valueOf(100))
                   .intValue();
    }
}
