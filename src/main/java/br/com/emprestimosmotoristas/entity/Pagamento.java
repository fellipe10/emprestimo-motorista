package br.com.emprestimosmotoristas.entity;

import br.com.emprestimosmotoristas.enums.StatusPagamento;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
    @Column(nullable = false)
    private StatusPagamento status;
    
    @Column(nullable = false)
    private LocalDateTime informadoEm;
    
    private LocalDateTime confirmadoEm;
    
    @ManyToOne
    @JoinColumn(name = "confirmado_por_id")
    private Usuario confirmadoPor;
    
    @Column(columnDefinition = "TEXT")
    private String observacao;
    
    @Column(columnDefinition = "TEXT")
    private String observacoes;
    
    @PrePersist
    public void prePersist() {
        if (informadoEm == null) informadoEm = LocalDateTime.now();
        if (acrescimo == null) acrescimo = BigDecimal.ZERO;
    }
}