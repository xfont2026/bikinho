package br.com.bikinho.api.contas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.bikinho.api.comum.ApiException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** O SMS contra uma Twilio de mentira: formato da chamada e tradução dos erros. */
class TwilioOtpSenderTest {

    HttpServer twilio;
    final AtomicReference<String> caminho = new AtomicReference<>();
    final AtomicReference<String> auth = new AtomicReference<>();
    final AtomicReference<String> corpo = new AtomicReference<>();
    final AtomicInteger resposta = new AtomicInteger(201);
    final AtomicReference<String> json = new AtomicReference<>("{\"sid\":\"SM1\"}");

    @BeforeEach
    void subir() throws Exception {
        twilio = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        twilio.createContext("/", ex -> {
            caminho.set(ex.getRequestURI().getPath());
            auth.set(ex.getRequestHeaders().getFirst("Authorization"));
            corpo.set(URLDecoder.decode(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), StandardCharsets.UTF_8));
            byte[] b = json.get().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(resposta.get(), b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        twilio.start();
    }

    @AfterEach
    void descer() {
        twilio.stop(0);
    }

    TwilioOtpSender sender(String remetente) {
        String url = "http://127.0.0.1:" + twilio.getAddress().getPort();
        return new TwilioOtpSender(url, url, "AC123", "tok", remetente,
                "Bikinho: seu codigo de acesso e {codigo}.");
    }

    @Test
    void mandaOSmsPeloMessagingServiceComAutenticacaoBasica() {
        sender("MG999").enviar("5511988881020", "123456");
        assertThat(caminho.get()).isEqualTo("/2010-04-01/Accounts/AC123/Messages.json");
        assertThat(auth.get()).isEqualTo("Basic " + Base64.getEncoder().encodeToString("AC123:tok".getBytes(StandardCharsets.UTF_8)));
        assertThat(corpo.get()).contains("To=+5511988881020", "MessagingServiceSid=MG999", "Body=Bikinho: seu codigo de acesso e 123456.");
    }

    @Test
    void numeroProprioVaiComoFrom() {
        sender("+15005550006").enviar("5511988881020", "123456");
        assertThat(corpo.get()).contains("From=+15005550006").doesNotContain("MessagingServiceSid");
    }

    @Test
    void numeroRecusadoViraErroDoUsuarioEFalhaDaTwilioVira503() {
        resposta.set(400);
        assertThatThrownBy(() -> sender("MG1").enviar("5511988881020", "1"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getBody().getProperties()).containsEntry("codigo", "telefone_sem_sms"));
        resposta.set(500);
        assertThatThrownBy(() -> sender("MG1").enviar("5511988881020", "1"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void semCredenciaisNaoSobe() {
        assertThatThrownBy(() -> new TwilioOtpSender("http://x", "http://x", "", "tok", "MG1", "{codigo}")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TwilioOtpSender("http://x", "http://x", "AC1", "tok", "MG1", "sem codigo")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void numeroSemMaisEhNormalizado() {
        sender("5511999990000").enviar("5511988881020", "123456");
        assertThat(corpo.get()).contains("From=+5511999990000");
    }

    @Test
    void verifyEnviaSemTextoProprioEConfereNaTwilio() {
        var s = sender("VA777");
        assertThat(s.codigoProprio()).isTrue();
        s.enviar("5511988881020", "ignorado");
        assertThat(caminho.get()).isEqualTo("/v2/Services/VA777/Verifications");
        assertThat(corpo.get()).contains("To=+5511988881020", "Channel=sms", "Locale=pt-br").doesNotContain("ignorado", "Body");

        resposta.set(200);
        json.set("{\"status\":\"approved\"}");
        assertThat(s.conferir("5511988881020", "654321")).isTrue();
        assertThat(caminho.get()).isEqualTo("/v2/Services/VA777/VerificationCheck");
        assertThat(corpo.get()).contains("Code=654321");

        json.set("{\"status\":\"pending\"}");
        assertThat(s.conferir("5511988881020", "000000")).isFalse();
        resposta.set(404);
        json.set("{\"code\":20404}");
        assertThat(s.conferir("5511988881020", "000000")).isFalse();
    }

    @Test
    void verifyComLimiteDaTwilioVira429() {
        resposta.set(429);
        assertThatThrownBy(() -> sender("VA1").enviar("5511988881020", "1"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(429));
    }
}
