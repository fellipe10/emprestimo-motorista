package br.com.emprestimosmotoristas.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Valores padrão da ficha / empréstimo (editáveis por empréstimo).
 * Configuráveis em application.properties com o prefixo "app.cobranca".
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.cobranca")
public class CobrancaProperties {
    
    /** Valor do empréstimo sugerido. */
    private BigDecimal valorEmprestimo = new BigDecimal("1000.00");
    
    /** Quantidade de parcelas diárias. */
    private int quantidadeParcelas = 20;
    
    /** Valor de cada parcela diária. */
    private BigDecimal valorParcela = new BigDecimal("75.00");
    
    /** Horário limite de pagamento de cada dia. */
    private LocalTime horarioLimite = LocalTime.of(22, 0);
    
    /** Multa fixa por dia de atraso. */
    private BigDecimal multaDiaria = new BigDecimal("50.00");
    
    /** Atraso superior a este número de dias consecutivos = vencimento antecipado do saldo. */
    private int diasVencimentoAntecipado = 3;
    
    /** Chave PIX (do credor) para pagamento das parcelas — aparece na ficha. */
    private String chavePixPagamento = "";
    
    /** Cidade usada no "Local e Data" da ficha quando o motorista não tem endereço. */
    private String cidadePadrao = "Goiânia";
    
    /** Fuso horário usado para decidir se o horário limite já passou. */
    private String fusoHorario = "America/Sao_Paulo";
}
