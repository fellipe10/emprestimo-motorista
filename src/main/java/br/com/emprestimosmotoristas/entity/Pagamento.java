package br.com.emprestimosmotoristas.entity;

import br.com.emprestimosmotoristas.enums.StatusPagamento;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Movimentação do empréstimo: pagamento informado/confirmado, multa por atraso,
 * quitação ou cancelamento.
 */
@Entity
@Table(name = "pagamentos")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Pagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "emprestimo_id")
    private Emprestimo emprestimo;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(precision = 10, scale = 2)
    private BigDecimal acrescimo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPagamento status;

    @Column(nullable = false)
    private LocalDateTime informadoEm;

    private LocalDateTime confirmadoEm;

    @ManyToOne
    @JoinColumn(name = "confirmado_por_id")
    private Usuario confirmadoPor;

    /** Para multas: o dia de atraso a que a multa se refere. */
    @Column(name = "data_referencia")
    private LocalDate dataReferencia;

    @Column(columnDefinition = "TEXT")
    private String observacao;
    
    // ── Comprovante (o arquivo fica no disco; aqui só as informações dele) ──
    /** Caminho relativo dentro da pasta de comprovantes, ex.: 2026/10/uuid.pdf */
    @Column(name = "comprovante_arquivo", length = 200)
    private String comprovanteArquivo;
    
    @Column(name = "comprovante_nome", length = 150)
    private String comprovanteNome;
    
    @Column(name = "comprovante_tipo", length = 50)
    private String comprovanteTipo;
    
    @Column(name = "comprovante_tamanho")
    private Long comprovanteTamanho;

    @PrePersist
    public void prePersist() {
        if (informadoEm == null) informadoEm = LocalDateTime.now();
        if (acrescimo == null) acrescimo = BigDecimal.ZERO;
    }

    @Transient
    public boolean isTemComprovante() {
        return comprovanteArquivo != null && !comprovanteArquivo.isBlank();
    }
    
    @Transient
    public boolean isComprovanteImagem() {
        return comprovanteTipo != null && comprovanteTipo.startsWith("image/");
    }
    
    /** Pagamento do motorista aguardando confirmação do admin. */
    @Transient
    public boolean isPendente() {
        return status == StatusPagamento.PAGAMENTO && confirmadoEm == null;
    }

    /** Pagamento do motorista já confirmado. */
    @Transient
    public boolean isConfirmado() {
        return status == StatusPagamento.PAGAMENTO && confirmadoEm != null;
    }

    /** Rótulo amigável para as telas. */
    @Transient
    public String getDescricaoStatus() {
        if (status == null) return "";
        return switch (status) {
            case PAGAMENTO -> confirmadoEm == null ? "Aguardando confirmação" : "Confirmado";
            case CONFIRMADO -> "Confirmado";
            case ACRESCIMO_ATRASO -> "Multa por atraso";
            case QUITACAO -> "Quitação";
            case CANCELAMENTO -> "Cancelado";
            case CRIACAO_EMPRESTIMO -> "Criação";
        };
    }

    /** Classe CSS do badge para as telas. */
    @Transient
    public String getBadgeClass() {
        if (status == null) return "badge-ativo";
        return switch (status) {
            case PAGAMENTO -> confirmadoEm == null ? "badge-pendente" : "badge-confirmado";
            case CONFIRMADO -> "badge-confirmado";
            case ACRESCIMO_ATRASO -> "badge-atrasado";
            case QUITACAO -> "badge-quitado";
            case CANCELAMENTO -> "badge-cancelado";
            case CRIACAO_EMPRESTIMO -> "badge-ativo";
        };
    }
}
