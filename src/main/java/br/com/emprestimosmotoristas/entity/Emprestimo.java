package br.com.emprestimosmotoristas.entity;

import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Empréstimo pago em parcelas diárias.
 *
 * Nomes de campos antigos foram mantidos para não precisar renomear colunas no banco:
 *  - valorDiaria        = valor de cada parcela diária
 *  - acrescimoPorAtraso = multa fixa por dia de atraso
 *  - dataInicio         = data de liberação do valor
 *
 * Colunas novas são "nullable" no banco para não quebrar empréstimos já existentes
 * (empréstimos antigos, sem parcelas, continuam funcionando no modo "legado").
 */
@Entity
@Table(name = "emprestimos")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Emprestimo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "motorista_id")
    private Motorista motorista;

    @NotNull(message = "Valor emprestado é obrigatório")
    @Positive(message = "Valor emprestado deve ser positivo")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorEmprestado;

    @NotNull(message = "Valor da parcela é obrigatório")
    @Positive(message = "Valor da parcela deve ser positivo")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorDiaria;

    @NotNull(message = "Quantidade de parcelas é obrigatória")
    @Min(value = 1, message = "Mínimo de 1 parcela")
    @Max(value = 365, message = "Máximo de 365 parcelas")
    @Column(name = "quantidade_parcelas")
    private Integer quantidadeParcelas;

    @NotNull(message = "Multa por dia de atraso é obrigatória")
    @PositiveOrZero(message = "Multa não pode ser negativa")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal acrescimoPorAtraso;

    @NotNull(message = "Horário limite de pagamento é obrigatório")
    @Column(nullable = false)
    private LocalTime horarioLimitePagamento;

    @NotNull(message = "Data de liberação é obrigatória")
    @Column(nullable = false)
    private LocalDate dataInicio;

    @NotNull(message = "Data da 1ª parcela é obrigatória")
    @Column(name = "data_primeira_parcela")
    private LocalDate dataPrimeiraParcela;

    @NotNull(message = "Informe após quantos dias de atraso o saldo vence por inteiro")
    @Min(value = 1, message = "Mínimo de 1 dia")
    @Column(name = "dias_vencimento_antecipado")
    private Integer diasVencimentoAntecipado;

    @Column(name = "chave_pix_pagamento")
    private String chavePixPagamento;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal saldoDevedor;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusEmprestimo status = StatusEmprestimo.ATIVO;

    @Column(columnDefinition = "TEXT")
    private String observacoes;

    // ── Controle da rotina de cobrança ────────────────────────────
    /** Último dia cujo horário limite já foi verificado pela rotina de atraso. */
    @Column(name = "ultimo_dia_processado")
    private LocalDate ultimoDiaProcessado;

    /** Quantos dias seguidos o motorista está em atraso. */
    @Column(name = "dias_atraso_consecutivos")
    private Integer diasAtrasoConsecutivos;

    /** Quando o saldo venceu por inteiro (vencimento antecipado). */
    @Column(name = "vencido_antecipadamente_em")
    private LocalDateTime vencidoAntecipadamenteEm;

    @Column(name = "criado_em")
    private LocalDateTime criadoEm;

    @PrePersist
    public void prePersist() {
        // O saldo é calculado pelo sistema a partir das parcelas (não há mais % fixo aqui).
        if (this.saldoDevedor == null) this.saldoDevedor = BigDecimal.ZERO;
        if (this.criadoEm == null) this.criadoEm = LocalDateTime.now();
        if (this.diasAtrasoConsecutivos == null) this.diasAtrasoConsecutivos = 0;
    }

    /** Empréstimo criado antes do modelo de parcelas (sem data da 1ª parcela). */
    @Transient
    public boolean isLegado() {
        return dataPrimeiraParcela == null || quantidadeParcelas == null;
    }

    /** Total do contrato = parcelas × valor da parcela. */
    @Transient
    public BigDecimal getTotalContrato() {
        if (isLegado() || valorDiaria == null) return saldoDevedor;
        return valorDiaria.multiply(BigDecimal.valueOf(quantidadeParcelas));
    }

    /** Data da última parcela. */
    @Transient
    public LocalDate getDataUltimaParcela() {
        if (isLegado()) return null;
        return dataPrimeiraParcela.plusDays(quantidadeParcelas - 1L);
    }

    @Transient
    public String getDescricaoStatus() {
        if (status == null) return "";
        return switch (status) {
            case ATIVO -> "Em dia";
            case ATRASADO -> "Atrasado";
            case VENCIDO -> "Vencido (saldo total)";
            case QUITADO -> "Quitado";
            case CANCELADO -> "Cancelado";
        };
    }

    @Transient
    public String getBadgeClass() {
        if (status == null) return "badge-ativo";
        return switch (status) {
            case ATIVO -> "badge-ativo";
            case ATRASADO -> "badge-atrasado";
            case VENCIDO -> "badge-vencido";
            case QUITADO -> "badge-quitado";
            case CANCELADO -> "badge-cancelado";
        };
    }

    @Transient
    public boolean isEmAberto() {
        return status == StatusEmprestimo.ATIVO
               || status == StatusEmprestimo.ATRASADO
               || status == StatusEmprestimo.VENCIDO;
    }
}
