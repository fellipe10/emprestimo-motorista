package br.com.emprestimosmotoristas.entity;

import br.com.emprestimosmotoristas.enums.StatusFicha;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * "Ficha de Cadastro e Termo de Adesão – Empréstimo".
 *
 * Guarda uma CÓPIA dos dados do motorista e das condições no momento do aceite
 * (se o cadastro do motorista mudar depois, a ficha assinada continua igual).
 *
 * Fluxo: RASCUNHO → (motorista dá o aceite) → EM_ANALISE → APROVADA / REPROVADA.
 */
@Entity
@Table(name = "fichas_adesao")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FichaAdesao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "motorista_id")
    private Motorista motorista;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusFicha status = StatusFicha.RASCUNHO;

    // ── 1. Dados do Emitente (Motorista) ──────────────────────────
    @NotBlank(message = "Nome completo obrigatório")
    private String nomeCompleto;

    @NotBlank(message = "CPF obrigatório")
    @Column(length = 14)
    private String cpf;

    @NotBlank(message = "RG ou CNH obrigatório")
    @Column(length = 30)
    private String rgCnh;

    @NotBlank(message = "Celular/WhatsApp obrigatório")
    private String celular;

    @NotBlank(message = "Chave PIX de recebimento obrigatória")
    private String chavePixRecebimento;

    @NotBlank(message = "Modelo/ano do carro obrigatório")
    @Column(length = 80)
    private String modeloAnoVeiculo;

    @NotBlank(message = "Placa obrigatória")
    @Column(length = 10)
    private String placa;

    // ── 2. Condições do Crédito ──────────────────────────────────
    @NotNull(message = "Valor do empréstimo obrigatório")
    @Positive(message = "Valor do empréstimo deve ser positivo")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorEmprestimo;

    @NotNull(message = "Quantidade de parcelas obrigatória")
    @Min(value = 1, message = "Mínimo de 1 parcela")
    @Max(value = 365, message = "Máximo de 365 parcelas")
    @Column(nullable = false)
    private Integer quantidadeParcelas;

    @NotNull(message = "Valor da parcela obrigatório")
    @Positive(message = "Valor da parcela deve ser positivo")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorParcela;

    @NotNull(message = "Horário limite obrigatório")
    @Column(nullable = false)
    private LocalTime horarioLimite;

    @Column(length = 200)
    private String chavePixPagamento;

    // ── 3. Cláusula de Atraso ────────────────────────────────────
    @NotNull(message = "Multa diária obrigatória")
    @PositiveOrZero(message = "Multa não pode ser negativa")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal multaDiaria;

    @NotNull(message = "Dias para vencimento antecipado obrigatório")
    @Min(value = 1, message = "Mínimo de 1 dia")
    @Column(nullable = false)
    private Integer diasVencimentoAntecipado;

    // ── 4. Cronograma (preenchido pelo admin na aprovação) ───────
    private LocalDate dataLiberacao;
    private LocalDate dataPrimeiraParcela;

    // ── 5. Declaração e Aceite (assinatura eletrônica) ───────────
    @Column(length = 120)
    private String localAssinatura;

    private LocalDateTime aceiteEm;

    @Column(length = 64)
    private String aceiteIp;

    @Column(length = 400)
    private String aceiteUserAgent;

    @ManyToOne
    @JoinColumn(name = "aceite_usuario_id")
    private Usuario aceiteUsuario;

    /** SHA-256 (hex) do texto exato que foi aceito. */
    @Column(length = 64)
    private String aceiteHash;

    /** Texto exato que foi aceito — é ele que gera o hash. */
    @Column(columnDefinition = "TEXT")
    private String textoAceito;

    // ── Análise ──────────────────────────────────────────────────
    @ManyToOne
    @JoinColumn(name = "analisado_por_id")
    private Usuario analisadoPor;

    private LocalDateTime analisadoEm;

    @Column(columnDefinition = "TEXT")
    private String motivoReprovacao;

    @OneToOne
    @JoinColumn(name = "emprestimo_id")
    private Emprestimo emprestimo;

    private LocalDateTime criadoEm;
    private LocalDateTime atualizadoEm;

    @PrePersist
    public void prePersist() {
        criadoEm = LocalDateTime.now();
        atualizadoEm = criadoEm;
    }

    @PreUpdate
    public void preUpdate() {
        atualizadoEm = LocalDateTime.now();
    }

    // ── Ajudantes para as telas ──────────────────────────────────
    @Transient
    public BigDecimal getTotalAPagar() {
        if (valorParcela == null || quantidadeParcelas == null) return BigDecimal.ZERO;
        return valorParcela.multiply(BigDecimal.valueOf(quantidadeParcelas));
    }

    @Transient
    public LocalDate getDataUltimaParcela() {
        if (dataPrimeiraParcela == null || quantidadeParcelas == null) return null;
        return dataPrimeiraParcela.plusDays(quantidadeParcelas - 1L);
    }

    @Transient
    public String getValorEmprestimoExtenso() {
        String s = br.com.emprestimosmotoristas.util.Extenso.reais(valorEmprestimo);
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    @Transient
    public String getMultaDiariaExtenso() {
        return br.com.emprestimosmotoristas.util.Extenso.reais(multaDiaria);
    }

    /** "23 de setembro de 2026" */
    @Transient
    public String getDataAceiteExtenso() {
        if (aceiteEm == null) return "";
        return aceiteEm.format(java.time.format.DateTimeFormatter.ofPattern(
                "dd 'de' MMMM 'de' yyyy", new java.util.Locale("pt", "BR")));
    }
    
    @Transient
    public boolean isEditavel() {
        return status == StatusFicha.RASCUNHO;
    }

    @Transient
    public boolean isAssinada() {
        return aceiteEm != null && aceiteHash != null;
    }

    @Transient
    public String getDescricaoStatus() {
        return switch (status) {
            case RASCUNHO -> "Rascunho";
            case EM_ANALISE -> "Em análise";
            case APROVADA -> "Aprovada";
            case REPROVADA -> "Reprovada";
            case CANCELADA -> "Cancelada";
        };
    }

    @Transient
    public String getBadgeClass() {
        return switch (status) {
            case RASCUNHO -> "badge-cancelado";
            case EM_ANALISE -> "badge-pendente";
            case APROVADA -> "badge-confirmado";
            case REPROVADA -> "badge-atrasado";
            case CANCELADA -> "badge-cancelado";
        };
    }
}
