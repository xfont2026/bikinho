package br.com.bikinho.api.contas;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Só para desenvolvimento: escreve o código no log em vez de enviar. */
@Component
@ConditionalOnProperty(name = "bikinho.otp.sender", havingValue = "log")
class LogOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(LogOtpSender.class);

    @Override
    public void enviar(String telefone, String codigo) {
        log.warn("[DEV] Código de login para {}: {}", telefone, codigo);
    }
}
