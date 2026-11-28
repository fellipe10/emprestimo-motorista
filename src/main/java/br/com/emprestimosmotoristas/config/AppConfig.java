package br.com.emprestimosmotoristas.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(CobrancaProperties.class)
public class AppConfig {
    
    /**
     * Relógio da aplicação no fuso configurado (padrão America/Sao_Paulo).
     * Toda regra de "passou das 22h?" usa este relógio, e não o fuso do servidor.
     */
    @Bean
    public Clock clock(CobrancaProperties props) {
        return Clock.system(ZoneId.of(props.getFusoHorario()));
    }
}
