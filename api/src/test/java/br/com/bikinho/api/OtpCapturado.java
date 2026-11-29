package br.com.bikinho.api;

import br.com.bikinho.api.contas.OtpSender;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestComponent;

/** Guarda o último código enviado por telefone para os testes fazerem login. */
@TestComponent
public class OtpCapturado implements OtpSender {

    public final Map<String, String> codigos = new ConcurrentHashMap<>();

    @Override
    public void enviar(String telefone, String codigo) {
        codigos.put(telefone, codigo);
    }
}
