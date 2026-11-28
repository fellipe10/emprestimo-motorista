package br.com.emprestimosmotoristas.entity;

import br.com.emprestimosmotoristas.enums.StatusParcela;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Uma parcela diária do empréstimo — é a linha do "Cartão de Controle de Pagamentos".
 * valorPago e pagaEm são recalculados pelo sistema a cada pagamento confirmado.
 */
@Entity
@Table(name = "parcelas",
       uniqueConstraints = @UniqueConstraint(columnNames = {"emprestimo_id", "numero"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Parcela {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "emprestimo_id")
    private Emprestimo emprestimo;

    @Column(nullable = false)
    private Integer numero;

    @Column(nullable = false)
    private LocalDate dataVencimento;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Builder.Default
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorPago = BigDecimal.ZERO;

    /** Data em que o motorista pagou o que completou esta parcela (o "visto"). */
    private LocalDate pagaEm;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusParcela status = StatusParcela.ABERTA;

    @Transient
    public BigDecimal getSaldo() {
        return valor.subtract(valorPago);
    }

    @Transient
    public boolean isPaga() {
        return status == StatusParcela.PAGA;
    }
}
