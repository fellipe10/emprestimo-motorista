package br.com.emprestimosmotoristas.entity;

import br.com.emprestimosmotoristas.enums.StatusEmprestimo;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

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
    
    @NotNull(message = "Valor da diária é obrigatório")
    @Positive(message = "Valor da diária deve ser positivo")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorDiaria;
    
    @NotNull(message = "Acréscimo por atraso é obrigatório")
    @Positive(message = "Acréscimo por atraso deve ser positivo")
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal acrescimoPorAtraso;
    
    @NotNull(message = "Horário limite de pagamento é obrigatório")
    @Column(nullable = false)
    private LocalTime horarioLimitePagamento;
    
    @NotNull(message = "Data de início é obrigatória")
    @Column(nullable = false)
    private LocalDate dataInicio;
    
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal saldoDevedor;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusEmprestimo status = StatusEmprestimo.ATIVO;
    
    @Column(columnDefinition = "TEXT")
    private String observacoes;
    
    @PrePersist
    public void prePersist() {
        this.saldoDevedor = this.valorEmprestado.multiply(new BigDecimal("1.44")); // ← correto
    }
}