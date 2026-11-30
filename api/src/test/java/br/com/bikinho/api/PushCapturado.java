package br.com.bikinho.api;

import br.com.bikinho.api.notificacoes.Push;
import br.com.bikinho.api.notificacoes.PushSender;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.boot.test.context.TestComponent;

/** Guarda os pushes enviados para os testes conferirem. Tokens com "Morto" simulam app desinstalado. */
@TestComponent
public class PushCapturado implements PushSender {

    public record Enviado(String token, Push push) {}

    public final List<Enviado> enviados = new CopyOnWriteArrayList<>();

    @Override
    public List<String> enviar(List<String> tokens, Push push) {
        tokens.forEach(t -> enviados.add(new Enviado(t, push)));
        return tokens.stream().filter(t -> t.contains("Morto")).toList();
    }

    public List<Enviado> para(String token) {
        return enviados.stream().filter(e -> e.token().equals(token)).toList();
    }
}
