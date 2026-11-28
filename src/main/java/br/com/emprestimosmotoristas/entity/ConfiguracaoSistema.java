package br.com.emprestimosmotoristas.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Configurações do sistema editáveis pelo admin na tela "Configurações".
 * Tabela de uma linha só (id = 1).
 */
@Entity
@Table(name = "configuracao_sistema")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ConfiguracaoSistema {

    public static final Long ID_UNICO = 1L;

    @Id
    private Long id;

    /** Chave PIX em que os motoristas pagam as parcelas. */
    @Column(length = 200)
    private String chavePixPagamento;

    private LocalDateTime atualizadoEm;

    @Column(length = 100)
    private String atualizadoPor;
}
