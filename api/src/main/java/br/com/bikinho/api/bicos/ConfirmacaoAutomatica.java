package br.com.bikinho.api.bicos;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ConfirmacaoAutomatica {

    private static final Logger log = LoggerFactory.getLogger(ConfirmacaoAutomatica.class);

    private final BicoRepository bicos;
    private final BicoService servico;
    private final Duration prazo;

    ConfirmacaoAutomatica(BicoRepository bicos, BicoService servico, @Value("${bikinho.confirmacao-automatica}") Duration prazo) {
        this.bicos = bicos;
        this.servico = servico;
        this.prazo = prazo;
    }

    @Scheduled(fixedDelayString = "PT10M", initialDelayString = "PT1M")
    void executar() {
        for (var id : bicos.concluidosAntesDe(Instant.now().minus(prazo))) {
            try {
                servico.confirmarAutomaticamente(id);
                log.info("Bico {} confirmado automaticamente após {}", id, prazo);
            } catch (RuntimeException e) {
                log.error("Falha ao confirmar automaticamente o bico {}", id, e);
            }
        }
    }
}
