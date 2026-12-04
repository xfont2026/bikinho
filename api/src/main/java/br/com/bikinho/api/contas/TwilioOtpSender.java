package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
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
 * SMS pela Twilio, em um de dois modos conforme o remetente:
 * <ul>
 *   <li>{@code VA…}: Twilio Verify (recomendado no Brasil). A Twilio escolhe o remetente, gera, envia e confere o código;
 *       a API só aplica os limites antes de pedir o envio.</li>
 *   <li>{@code MG…} (Messaging Service) ou um número com SMS ({@code +…}): a API gera o código e manda o texto pronto.</li>
 * </ul>
 */
@Component
@ConditionalOnProperty(name = "bikinho.otp.sender", havingValue = "twilio")
class TwilioOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(TwilioOtpSender.class);

    private final RestClient http;
    private final RestClient verify;
    private final String accountSid;
    private final String remetente;
    private final String mensagem;
    private final boolean modoVerify;

    TwilioOtpSender(@Value("${bikinho.otp.twilio.api-url:https://api.twilio.com}") String apiUrl,
                    @Value("${bikinho.otp.twilio.verify-url:https://verify.twilio.com}") String verifyUrl,
                    @Value("${bikinho.otp.twilio.account-sid}") String accountSid,
                    @Value("${bikinho.otp.twilio.auth-token}") String authToken,
                    @Value("${bikinho.otp.twilio.remetente}") String remetente,
                    @Value("${bikinho.otp.mensagem}") String mensagem) {
        if (accountSid.isBlank() || authToken.isBlank() || remetente.isBlank()) {
            throw new IllegalStateException("SMS sem credenciais: defina BIKINHO_TWILIO_ACCOUNT_SID, BIKINHO_TWILIO_AUTH_TOKEN e BIKINHO_TWILIO_REMETENTE.");
        }
        remetente = remetente.strip();
        this.modoVerify = remetente.startsWith("VA");
        if (!modoVerify && !mensagem.contains("{codigo}")) {
            throw new IllegalStateException("bikinho.otp.mensagem precisa conter {codigo}.");
        }
        String basic = "Basic " + Base64.getEncoder().encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
        this.http = RestClient.builder().baseUrl(apiUrl).defaultHeader("Authorization", basic).build();
        this.verify = RestClient.builder().baseUrl(verifyUrl).defaultHeader("Authorization", basic).build();
        this.accountSid = accountSid;
        // número sem "+" (ex.: 5511…) é aceito e normalizado para E.164; a Twilio recusa o From sem ele
        this.remetente = modoVerify || remetente.startsWith("MG") || remetente.startsWith("+") ? remetente : "+" + remetente;
        this.mensagem = mensagem;
        log.info("SMS de login pela Twilio ({}).", modoVerify ? "Verify" : remetente.startsWith("MG") ? "Messaging Service" : "número próprio");
    }

    @Override
    public boolean codigoProprio() {
        return modoVerify;
    }

    @Override
    public void enviar(String telefone, String codigo) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("To", "+" + telefone);
        try {
            if (modoVerify) {
                form.add("Channel", "sms");
                form.add("Locale", "pt-br");
                verify.post().uri("/v2/Services/{sid}/Verifications", remetente)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().toBodilessEntity();
            } else {
                form.add(remetente.startsWith("MG") ? "MessagingServiceSid" : "From", remetente);
                form.add("Body", mensagem.replace("{codigo}", codigo));
                http.post().uri("/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().toBodilessEntity();
            }
        } catch (RestClientResponseException e) {
            // 400 = número inválido ou que não recebe SMS (21211/21614/60200/60205); 429 = limite da própria Twilio (60203)
            log.error("Twilio recusou o SMS para {}: {} {}", OtpService.mascarar(telefone), e.getStatusCode(), e.getResponseBodyAsString());
            if (e.getStatusCode().value() == 400) {
                throw ApiException.invalido("telefone_sem_sms", "Não conseguimos enviar SMS para este número. Confira o celular com DDD.");
            }
            if (e.getStatusCode().value() == 429) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "otp_limite_telefone",
                        "Muitos códigos pedidos para este número. Tente de novo mais tarde.");
            }
            throw indisponivel();
        } catch (RestClientException e) {
            log.error("Falha ao falar com a Twilio para {}: {}", OtpService.mascarar(telefone), e.getMessage());
            throw indisponivel();
        }
    }

    @Override
    public boolean conferir(String telefone, String codigo) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("To", "+" + telefone);
        form.add("Code", codigo);
        try {
            Map<?, ?> r = verify.post().uri("/v2/Services/{sid}/VerificationCheck", remetente)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Map.class);
            return r != null && "approved".equals(r.get("status"));
        } catch (RestClientResponseException e) {
            // 404 = verificação expirada, já usada ou com tentativas esgotadas na Twilio: para o usuário é código inválido
            if (e.getStatusCode().value() == 404) {
                return false;
            }
            log.error("Twilio não conferiu o código de {}: {} {}", OtpService.mascarar(telefone), e.getStatusCode(), e.getResponseBodyAsString());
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
