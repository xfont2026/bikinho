package br.com.bikinho.api.notificacoes;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Só para desenvolvimento: escreve a notificação no log em vez de enviar. */
@Component
@ConditionalOnProperty(name = "bikinho.push.sender", havingValue = "log")
class LogPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(LogPushSender.class);

    @Override
    public List<String> enviar(List<String> tokens, Push push) {
        log.info("[DEV] Push para {} aparelho(s): {} — {} {}", tokens.size(), push.titulo(), push.corpo(), push.dados());
        return List.of();
    }
}
