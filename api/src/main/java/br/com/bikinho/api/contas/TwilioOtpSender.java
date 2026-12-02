package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * SMS pela API de mensagens da Twilio. O remetente é um Messaging Service (MG…, recomendado: a Twilio escolhe o número
 * e cuida das regras de cada país) ou um número próprio (+…).
 */
@Component
@ConditionalOnProperty(name = "bikinho.otp.sender", havingValue = "twilio")
class TwilioOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(TwilioOtpSender.class);

    private final RestClient http;
    private final String accountSid;
    private final String remetente;
    private final String mensagem;

    TwilioOtpSender(@Value("${bikinho.otp.twilio.api-url:https://api.twilio.com}") String apiUrl,
                    @Value("${bikinho.otp.twilio.account-sid}") String accountSid,
                    @Value("${bikinho.otp.twilio.auth-token}") String authToken,
                    @Value("${bikinho.otp.twilio.remetente}") String remetente,
                    @Value("${bikinho.otp.mensagem}") String mensagem) {
        if (accountSid.isBlank() || authToken.isBlank() || remetente.isBlank()) {
            throw new IllegalStateException("SMS sem credenciais: defina BIKINHO_TWILIO_ACCOUNT_SID, BIKINHO_TWILIO_AUTH_TOKEN e BIKINHO_TWILIO_REMETENTE.");
        }
        if (!mensagem.contains("{codigo}")) {
            throw new IllegalStateException("bikinho.otp.mensagem precisa conter {codigo}.");
        }
        String basic = Base64.getEncoder().encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
        this.http = RestClient.builder().baseUrl(apiUrl).defaultHeader("Authorization", "Basic " + basic).build();
        this.accountSid = accountSid;
        this.remetente = remetente;
        this.mensagem = mensagem;
    }

    @Override
    public void enviar(String telefone, String codigo) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("To", "+" + telefone);
        form.add(remetente.startsWith("MG") ? "MessagingServiceSid" : "From", remetente);
        form.add("Body", mensagem.replace("{codigo}", codigo));
        try {
            http.post().uri("/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            // 400 com código 21211/21614 = número inválido ou que não recebe SMS; o resto é problema nosso ou da Twilio
            log.error("Twilio recusou o SMS para {}: {} {}", OtpService.mascarar(telefone), e.getStatusCode(), e.getResponseBodyAsString());
            if (e.getStatusCode().value() == 400) {
                throw ApiException.invalido("telefone_sem_sms", "Não conseguimos enviar SMS para este número. Confira o celular com DDD.");
            }
            throw indisponivel();
        } catch (RestClientException e) {
            log.error("Falha ao falar com a Twilio para {}: {}", OtpService.mascarar(telefone), e.getMessage());
            throw indisponivel();
        }
    }

    private static ApiException indisponivel() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "sms_indisponivel",
                "Não foi possível enviar o SMS agora. Tente de novo em instantes.");
    }
}
