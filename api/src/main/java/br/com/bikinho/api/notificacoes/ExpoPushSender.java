package br.com.bikinho.api.notificacoes;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Envia pelo serviço de push do Expo, que repassa para FCM (Android) e APNs (iOS).
 * O access token é opcional; só é exigido se "enhanced push security" estiver ligado no projeto Expo.
 */
@Component
@ConditionalOnProperty(name = "bikinho.push.sender", havingValue = "expo")
class ExpoPushSender implements PushSender {

    private static final Logger log = LoggerFactory.getLogger(ExpoPushSender.class);
    private static final int LOTE = 100; // limite do Expo por requisição

    private final RestClient http;

    ExpoPushSender(@Value("${bikinho.push.expo-access-token:}") String accessToken) {
        var b = RestClient.builder().baseUrl("https://exp.host/--/api/v2").defaultHeader("Accept", "application/json");
        if (!accessToken.isBlank()) {
            b.defaultHeader("Authorization", "Bearer " + accessToken);
        }
        this.http = b.build();
    }

    record Mensagem(String to, String title, String body, Map<String, String> data, String sound, String channelId, String priority) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Resposta(List<Ticket> data) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Ticket(String status, String message, Map<String, Object> details) {}

    @Override
    public List<String> enviar(List<String> tokens, Push push) {
        List<String> invalidos = new ArrayList<>();
        for (int i = 0; i < tokens.size(); i += LOTE) {
            List<String> lote = tokens.subList(i, Math.min(i + LOTE, tokens.size()));
            List<Mensagem> msgs = lote.stream()
                    .map(t -> new Mensagem(t, push.titulo(), push.corpo(), push.dados(), "default", "bicos", "high"))
                    .toList();
            try {
                Resposta r = http.post().uri("/push/send").contentType(MediaType.APPLICATION_JSON).body(msgs)
                        .retrieve().body(Resposta.class);
                if (r == null || r.data() == null) continue;
                for (int j = 0; j < r.data().size() && j < lote.size(); j++) {
                    Ticket t = r.data().get(j);
                    if (!"error".equals(t.status())) continue;
                    Object erro = t.details() == null ? null : t.details().get("error");
                    if ("DeviceNotRegistered".equals(erro)) {
                        invalidos.add(lote.get(j));
                    } else {
                        log.warn("Push recusado pelo Expo: {} ({})", t.message(), erro);
                    }
                }
            } catch (RuntimeException e) {
                // push é melhor-esforço: falha aqui nunca pode afetar o fluxo do bico
                log.warn("Falha ao enviar push pelo Expo: {}", e.getMessage());
            }
        }
        return invalidos;
    }
}
