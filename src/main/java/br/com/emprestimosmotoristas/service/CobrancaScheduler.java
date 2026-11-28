package br.com.emprestimosmotoristas.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Roda a rotina de atraso automaticamente.
 *  - a cada 15 minutos (pega o horário limite de cada empréstimo, ex.: 22:00);
 *  - e uma vez quando o sistema sobe (recupera os dias em que o servidor ficou desligado).
 * Pode ser desligada com app.cobranca.rotina-ativa=false.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CobrancaScheduler {
    
    private final CobrancaService cobrancaService;
    
    @org.springframework.beans.factory.annotation.Value("${app.cobranca.rotina-ativa:true}")
    private boolean rotinaAtiva;
    
    @EventListener(ApplicationReadyEvent.class)
    public void aoIniciar() {
        executar("inicialização");
    }
    
    @Scheduled(cron = "${app.cobranca.cron:0 */15 * * * *}", zone = "${app.cobranca.fuso-horario:America/Sao_Paulo}")
    public void periodico() {
        executar("agendada");
    }
    
    private void executar(String origem) {
        if (!rotinaAtiva) return;
        try {
            cobrancaService.processarAtrasos();
        } catch (RuntimeException e) {
            log.error("Erro na rotina de cobrança ({})", origem, e);
        }
    }
}
