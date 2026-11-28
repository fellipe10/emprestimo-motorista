package br.com.emprestimosmotoristas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class EmprestimosMotoristasApplication {
    
    public static void main(String[] args) {
        // Toda a regra de horário limite (ex.: 22:00) é no horário de Brasília,
        // independentemente do fuso do servidor.
        TimeZone.setDefault(TimeZone.getTimeZone(
                System.getenv().getOrDefault("APP_TIMEZONE", "America/Sao_Paulo")));
        SpringApplication.run(EmprestimosMotoristasApplication.class, args);
    }
    
}
