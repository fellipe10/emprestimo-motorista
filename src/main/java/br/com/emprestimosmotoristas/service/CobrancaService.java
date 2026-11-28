package br.com.emprestimosmotoristas.service;

import br.com.emprestimosmotoristas.entity.Emprestimo;
import br.com.emprestimosmotoristas.entity.Pagamento;
import br.com.emprestimosmotoristas.entity.Parcela;
import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import br.com.emprestimosmotoristas.enums.StatusPagamento;
import br.com.emprestimosmotoristas.enums.StatusParcela;
import br.com.emprestimosmotoristas.repository.EmprestimoRepository;
import br.com.emprestimosmotoristas.repository.PagamentoRepository;
import br.com.emprestimosmotoristas.repository.ParcelaRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Regras de cobrança do empréstimo por parcelas:
 *  - gera as parcelas diárias;
 *  - recalcula saldo e "visto" das parcelas a cada pagamento/multa (abatimento na ordem cronológica);
 *  - rotina diária de atraso: multa por dia e vencimento antecipado.
 */
@Slf4j
@Service
public class CobrancaService {

    public static final List<StatusEmprestimo> EM_ABERTO =
            List.of(StatusEmprestimo.ATIVO, StatusEmprestimo.ATRASADO, StatusEmprestimo.VENCIDO);

    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmprestimoRepository emprestimoRepository;
    private final ParcelaRepository parcelaRepository;
    private final PagamentoRepository pagamentoRepository;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    public CobrancaService(EmprestimoRepository emprestimoRepository,
                           ParcelaRepository parcelaRepository,
                           PagamentoRepository pagamentoRepository,
                           Clock clock,
                           PlatformTransactionManager transactionManager) {
        this.emprestimoRepository = emprestimoRepository;
        this.parcelaRepository = parcelaRepository;
        this.pagamentoRepository = pagamentoRepository;
        this.clock = clock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public LocalDateTime agora() {
        return LocalDateTime.now(clock);
    }

    public LocalDate hoje() {
        return LocalDate.now(clock);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  GERAÇÃO DAS PARCELAS
    // ═════════════════════════════════════════════════════════════════════
    @Transactional
    public List<Parcela> gerarParcelas(Emprestimo emprestimo) {
        if (emprestimo.isLegado()) {
            throw new IllegalStateException("Empréstimo sem data da 1ª parcela/quantidade: não é possível gerar parcelas.");
        }
        if (parcelaRepository.existsByEmprestimoId(emprestimo.getId())) {
            throw new IllegalStateException("As parcelas deste empréstimo já foram geradas.");
        }

        List<Parcela> parcelas = new ArrayList<>();
        for (int i = 1; i <= emprestimo.getQuantidadeParcelas(); i++) {
            parcelas.add(Parcela.builder()
                                .emprestimo(emprestimo)
                                .numero(i)
                                .dataVencimento(emprestimo.getDataPrimeiraParcela().plusDays(i - 1L))
                                .valor(emprestimo.getValorDiaria())
                                .valorPago(BigDecimal.ZERO)
                                .status(StatusParcela.ABERTA)
                                .build());
        }
        return parcelaRepository.saveAll(parcelas);
    }

    public List<Parcela> listarParcelas(Long emprestimoId) {
        return parcelaRepository.findAllByEmprestimoIdOrderByNumeroAsc(emprestimoId);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  RECÁLCULO DE SALDO / VISTO DAS PARCELAS
    // ═════════════════════════════════════════════════════════════════════

    /** Um débito do motorista: uma parcela ou uma multa. */
    private static final class Debito {
        final LocalDate data;
        final int ordem;          // no mesmo dia: parcela (0) antes da multa (1)
        final int numero;
        final BigDecimal valor;
        final Parcela parcela;    // null quando é multa
        BigDecimal pago = BigDecimal.ZERO;

        Debito(LocalDate data, int ordem, int numero, BigDecimal valor, Parcela parcela) {
            this.data = data;
            this.ordem = ordem;
            this.numero = numero;
            this.valor = valor;
            this.parcela = parcela;
        }
    }

    /**
     * Recalcula tudo a partir do zero (é idempotente):
     * pagamentos confirmados abatem os débitos na ordem cronológica
     * (parcela do dia → multa do dia → parcela do dia seguinte...).
     */
    @Transactional
    public void recalcular(Emprestimo emprestimo) {
        if (emprestimo.isLegado()) {
            return; // empréstimo antigo: saldo controlado manualmente (modo legado)
        }

        List<Parcela> parcelas = parcelaRepository.findAllByEmprestimoIdOrderByNumeroAsc(emprestimo.getId());
        List<Pagamento> movimentos = pagamentoRepository.findAllByEmprestimoId(emprestimo.getId());

        List<Debito> debitos = new ArrayList<>();
        for (Parcela p : parcelas) {
            if (p.getStatus() == StatusParcela.CANCELADA) continue;
            debitos.add(new Debito(p.getDataVencimento(), 0, p.getNumero(), p.getValor(), p));
        }
        for (Pagamento m : movimentos) {
            if (m.getStatus() == StatusPagamento.ACRESCIMO_ATRASO) {
                debitos.add(new Debito(dataDaMulta(m), 1, 0, m.getValor(), null));
            }
        }
        debitos.sort(Comparator.comparing((Debito d) -> d.data)
                               .thenComparingInt(d -> d.ordem)
                               .thenComparingInt(d -> d.numero));

        List<Pagamento> pagos = movimentos.stream()
                                          .filter(Pagamento::isConfirmado)
                                          .sorted(Comparator.comparing(Pagamento::getInformadoEm)
                                                            .thenComparing(Pagamento::getId))
                                          .toList();

        // Zera e redistribui
        for (Parcela p : parcelas) {
            if (p.getStatus() == StatusParcela.CANCELADA) continue;
            p.setValorPago(BigDecimal.ZERO);
            p.setPagaEm(null);
        }

        int idx = 0;
        for (Pagamento pg : pagos) {
            BigDecimal disponivel = pg.getValor();
            while (disponivel.signum() > 0 && idx < debitos.size()) {
                Debito d = debitos.get(idx);
                BigDecimal falta = d.valor.subtract(d.pago);
                BigDecimal usa = disponivel.min(falta);
                d.pago = d.pago.add(usa);
                disponivel = disponivel.subtract(usa);
                if (d.parcela != null) {
                    d.parcela.setValorPago(d.pago);
                }
                if (d.pago.compareTo(d.valor) >= 0) {
                    if (d.parcela != null) {
                        d.parcela.setPagaEm(pg.getInformadoEm().toLocalDate());
                    }
                    idx++;
                }
            }
        }

        BigDecimal totalDevido = debitos.stream().map(d -> d.valor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPago = pagos.stream().map(Pagamento::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal saldo = totalDevido.subtract(totalPago).max(BigDecimal.ZERO);

        LocalDateTime agora = agora();
        boolean vencidoAntecipado = emprestimo.getStatus() == StatusEmprestimo.VENCIDO;
        boolean algumaAtrasada = false;
        boolean todasPagas = true;
        for (Parcela p : parcelas) {
            if (p.getStatus() == StatusParcela.CANCELADA) continue;
            if (p.getValorPago().compareTo(p.getValor()) >= 0) {
                p.setStatus(StatusParcela.PAGA);
            } else {
                todasPagas = false;
                if (vencidoAntecipado || prazoPassou(p.getDataVencimento(), emprestimo.getHorarioLimitePagamento(), agora)) {
                    p.setStatus(StatusParcela.ATRASADA);
                    algumaAtrasada = true;
                } else {
                    p.setStatus(StatusParcela.ABERTA);
                }
            }
        }
        parcelaRepository.saveAll(parcelas);

        emprestimo.setSaldoDevedor(saldo);

        if (emprestimo.getStatus() != StatusEmprestimo.CANCELADO) {
            if (saldo.signum() == 0 && todasPagas) {
                if (emprestimo.getStatus() != StatusEmprestimo.QUITADO) {
                    emprestimo.setStatus(StatusEmprestimo.QUITADO);
                    if (!pagamentoRepository.existsByEmprestimoIdAndStatus(emprestimo.getId(), StatusPagamento.QUITACAO)) {
                        pagamentoRepository.save(Pagamento.builder()
                                                          .emprestimo(emprestimo)
                                                          .valor(BigDecimal.ZERO)
                                                          .status(StatusPagamento.QUITACAO)
                                                          .informadoEm(agora)
                                                          .confirmadoEm(agora)
                                                          .observacao("Empréstimo quitado.")
                                                          .build());
                    }
                }
            } else if (!vencidoAntecipado) {
                emprestimo.setStatus(algumaAtrasada ? StatusEmprestimo.ATRASADO : StatusEmprestimo.ATIVO);
            }
        }
        emprestimoRepository.save(emprestimo);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  ROTINA DE ATRASO (multa diária + vencimento antecipado)
    // ═════════════════════════════════════════════════════════════════════

    /**
     * Processa todos os empréstimos em aberto. Cada empréstimo roda na sua própria
     * transação, para que um erro em um não impeça os outros.
     * @return quantidade de multas lançadas
     */
    public int processarAtrasos() {
        List<Long> ids = emprestimoRepository.findAllByStatusIn(EM_ABERTO).stream()
                                             .filter(e -> !e.isLegado())
                                             .map(Emprestimo::getId)
                                             .toList();
        int multas = 0;
        for (Long id : ids) {
            try {
                Integer lancadas = transactionTemplate.execute(status -> processarEmprestimo(id));
                multas += lancadas != null ? lancadas : 0;
            } catch (RuntimeException ex) {
                log.error("Falha ao processar atraso do empréstimo #{}", id, ex);
            }
        }
        if (multas > 0) {
            log.info("Rotina de cobrança: {} multa(s) lançada(s).", multas);
        }
        return multas;
    }

    /**
     * Verifica, dia a dia, cada horário limite que já passou e ainda não foi verificado.
     * No dia D: se o que o motorista pagou (confirmado ou aguardando confirmação) até o
     * horário limite de D não cobre as parcelas vencidas até D + multas anteriores → atraso.
     */
    @Transactional
    public int processarEmprestimo(Long emprestimoId) {
        Emprestimo e = emprestimoRepository.findById(emprestimoId).orElseThrow();
        if (!e.isEmAberto() || e.isLegado()) return 0;

        LocalDateTime agora = agora();
        LocalTime limite = e.getHorarioLimitePagamento();
        LocalDate ultimoPrazoVencido = agora.toLocalTime().isAfter(limite)
                                       ? agora.toLocalDate()
                                       : agora.toLocalDate().minusDays(1);
        LocalDate inicio = e.getUltimoDiaProcessado() == null
                           ? e.getDataPrimeiraParcela()
                           : e.getUltimoDiaProcessado().plusDays(1);

        if (inicio.isAfter(ultimoPrazoVencido)) {
            recalcular(e);
            return 0;
        }

        List<Parcela> parcelas = parcelaRepository.findAllByEmprestimoIdOrderByNumeroAsc(e.getId());
        List<Pagamento> movimentos = pagamentoRepository.findAllByEmprestimoId(e.getId());
        List<Pagamento> multas = new ArrayList<>(movimentos.stream()
                                                          .filter(m -> m.getStatus() == StatusPagamento.ACRESCIMO_ATRASO)
                                                          .toList());
        // Pagamentos do motorista que não foram cancelados (confirmados ou aguardando confirmação)
        List<Pagamento> pagamentosMotorista = movimentos.stream()
                                                        .filter(m -> m.getStatus() == StatusPagamento.PAGAMENTO)
                                                        .toList();

        int consecutivos = e.getDiasAtrasoConsecutivos() != null ? e.getDiasAtrasoConsecutivos() : 0;
        int lancadas = 0;

        for (LocalDate d = inicio; !d.isAfter(ultimoPrazoVencido); d = d.plusDays(1)) {
            final LocalDate dia = d;
            final LocalDateTime prazo = dia.atTime(limite);
            final boolean vencido = e.getStatus() == StatusEmprestimo.VENCIDO;

            BigDecimal devidoParcelas = parcelas.stream()
                                                .filter(p -> p.getStatus() != StatusParcela.CANCELADA)
                                                .filter(p -> vencido || !p.getDataVencimento().isAfter(dia))
                                                .map(Parcela::getValor)
                                                .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal devidoMultas = multas.stream()
                                            .filter(m -> dataDaMulta(m).isBefore(dia))
                                            .map(Pagamento::getValor)
                                            .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal pago = pagamentosMotorista.stream()
                                                 .filter(p -> !p.getInformadoEm().isAfter(prazo))
                                                 .map(Pagamento::getValor)
                                                 .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (pago.compareTo(devidoParcelas.add(devidoMultas)) < 0) {
                consecutivos++;
                BigDecimal valorMulta = e.getAcrescimoPorAtraso();
                if (valorMulta != null && valorMulta.signum() > 0) {
                    Pagamento multa = pagamentoRepository.save(
                            Pagamento.builder()
                                     .emprestimo(e)
                                     .valor(valorMulta)
                                     .acrescimo(valorMulta)
                                     .status(StatusPagamento.ACRESCIMO_ATRASO)
                                     .dataReferencia(dia)
                                     .informadoEm(prazo)
                                     .confirmadoEm(agora)
                                     .observacao("Multa por atraso – dia " + dia.format(DATA_BR))
                                     .build());
                    multas.add(multa);
                    lancadas++;
                }
                if (consecutivos > e.getDiasVencimentoAntecipado() && e.getStatus() != StatusEmprestimo.VENCIDO) {
                    e.setStatus(StatusEmprestimo.VENCIDO);
                    e.setVencidoAntecipadamenteEm(agora);
                    log.warn("Empréstimo #{} vencido antecipadamente ({} dias seguidos de atraso).",
                             e.getId(), consecutivos);
                }
            } else {
                consecutivos = 0;
            }
            e.setUltimoDiaProcessado(dia);
        }

        e.setDiasAtrasoConsecutivos(consecutivos);
        emprestimoRepository.save(e);
        recalcular(e);
        return lancadas;
    }

    /** Lançamento manual de multa pelo admin (tela de Atrasos). */
    @Transactional
    public void lancarMultaManual(Emprestimo e, BigDecimal valor, String usuarioObs) {
        LocalDateTime agora = agora();
        pagamentoRepository.save(Pagamento.builder()
                                          .emprestimo(e)
                                          .valor(valor)
                                          .acrescimo(valor)
                                          .status(StatusPagamento.ACRESCIMO_ATRASO)
                                          .dataReferencia(agora.toLocalDate())
                                          .informadoEm(agora)
                                          .confirmadoEm(agora)
                                          .observacao(usuarioObs)
                                          .build());
        recalcular(e);
    }

    // ═════════════════════════════════════════════════════════════════════
    //  AJUDANTES
    // ═════════════════════════════════════════════════════════════════════

    /** true se o horário limite do dia de vencimento já passou. */
    public boolean prazoPassou(LocalDate vencimento, LocalTime limite, LocalDateTime agora) {
        return agora.isAfter(vencimento.atTime(limite));
    }

    private static LocalDate dataDaMulta(Pagamento multa) {
        return multa.getDataReferencia() != null
               ? multa.getDataReferencia()
               : multa.getInformadoEm().toLocalDate();
    }

    /** Soma dos pagamentos do motorista que ainda aguardam confirmação. */
    public BigDecimal totalPendente(Long emprestimoId) {
        return pagamentoRepository.findAllByEmprestimoIdAndStatus(emprestimoId, StatusPagamento.PAGAMENTO).stream()
                                  .filter(Pagamento::isPendente)
                                  .map(Pagamento::getValor)
                                  .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Soma dos pagamentos confirmados. */
    public BigDecimal totalPago(Long emprestimoId) {
        return pagamentoRepository.findAllByEmprestimoIdAndStatus(emprestimoId, StatusPagamento.PAGAMENTO).stream()
                                  .filter(Pagamento::isConfirmado)
                                  .map(Pagamento::getValor)
                                  .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Soma das multas lançadas. */
    public BigDecimal totalMultas(Long emprestimoId) {
        return pagamentoRepository.findAllByEmprestimoIdAndStatus(emprestimoId, StatusPagamento.ACRESCIMO_ATRASO).stream()
                                  .map(Pagamento::getValor)
                                  .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
