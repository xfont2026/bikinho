package br.com.bikinho.api.notificacoes;

import br.com.bikinho.api.bicos.BicoStatusAlterado;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Ponto de entrada das notificações (push, WhatsApp, e-mail). Roda só depois do commit, fora da transação.
 * Por enquanto registra no log; os canais entram na fase 3.
 */
@Component
class NotificacaoListener {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoListener.class);

    @Async
    @TransactionalEventListener
    void aoMudarBico(BicoStatusAlterado e) {
        log.info("Notificar: bico {} {} → {}", e.bicoId(), e.de(), e.para());
    }
}
