package br.com.emprestimosmotoristas.entity;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Endereco {
    
    @NotBlank(message = "Logradouro obrigatório")
    private String logradouro;
    
    @NotBlank(message = "Número obrigatório")
    private String numero;
    
    private String complemento;
    
    @NotBlank(message = "Bairro obrigatório")
    private String bairro;
    
    @NotBlank(message = "Cidade obrigatória")
    private String cidade;
    
    @NotBlank(message = "Estado obrigatório")
    private String estado;
    
    @NotBlank(message = "CEP obrigatório")
    private String cep;
}