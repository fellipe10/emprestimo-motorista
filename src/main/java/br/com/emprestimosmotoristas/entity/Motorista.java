package br.com.emprestimosmotoristas.entity;

import jakarta.persistence.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "motoristas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Motorista {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotBlank(message = "Nome obrigatório")
    @Column(nullable = false)
    private String nome;
    
    @NotBlank(message = "CPF obrigatório")
    @Column(nullable = false, unique = true, length = 14)
    private String cpf;
    
    @NotBlank(message = "Telefone obrigatório")
    @Column(nullable = false)
    private String telefone;
    
    @NotBlank(message = "Placa obrigatória")
    @Column(nullable = false)
    private String placaVeiculo;
    
    @NotBlank(message = "Chave Pix obrigatória")
    @Column(nullable = false)
    private String chavePix;
    
    @Valid
    @Embedded
    private Endereco endereco;
    
    @Column(nullable = false)
    private boolean ativo = true;
    
    @Column(name = "criado_em")
    private LocalDateTime criadoEm;
    
    @OneToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;
    
    @OneToMany(mappedBy = "motorista", fetch = FetchType.LAZY)
    private List<Emprestimo> emprestimos;
    
    @PrePersist
    public void prePersist() {
        this.criadoEm = LocalDateTime.now();
    }
}