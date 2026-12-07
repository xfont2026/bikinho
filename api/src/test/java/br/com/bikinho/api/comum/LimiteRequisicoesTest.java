package br.com.bikinho.api.comum;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LimiteRequisicoesTest {

    final AtomicLong agora = new AtomicLong(1_000_000_000L);

    LimiteRequisicoes filtro(int auth, int publicas, int geral) {
        var f = new LimiteRequisicoes(auth, publicas, geral);
        f.relogio = agora::get;
        return f;
    }

    int status(LimiteRequisicoes f, String uri, String ip) throws Exception {
        var req = new MockHttpServletRequest("POST", uri);
        req.setRemoteAddr(ip);
        var res = new MockHttpServletResponse();
        f.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void loginTemTetoPorIpEVoltaNoMinutoSeguinte() throws Exception {
        var f = filtro(3, 0, 0);
        for (int i = 0; i < 3; i++) assertThat(status(f, "/api/v1/auth/token", "1.1.1.1")).isEqualTo(200);
        assertThat(status(f, "/api/v1/auth/token", "1.1.1.1")).isEqualTo(429);
        assertThat(status(f, "/api/v1/auth/token", "2.2.2.2")).isEqualTo(200);   // outro IP não é afetado
        assertThat(status(f, "/api/v1/bicos", "1.1.1.1")).isEqualTo(200);        // outro grupo, desligado
        agora.addAndGet(60_000);
        assertThat(status(f, "/api/v1/auth/token", "1.1.1.1")).isEqualTo(200);
    }

    @Test
    void rotasPublicasEGeralTemTetosProprios() throws Exception {
        var f = filtro(0, 1, 2);
        assertThat(status(f, "/api/v1/estimativas", "1.1.1.1")).isEqualTo(200);
        assertThat(status(f, "/api/v1/webhooks/pagamentos/mercadopago", "1.1.1.1")).isEqualTo(429);
        assertThat(status(f, "/api/v1/bicos", "1.1.1.1")).isEqualTo(200);
        assertThat(status(f, "/api/v1/bicos", "1.1.1.1")).isEqualTo(200);
        assertThat(status(f, "/api/v1/bicos", "1.1.1.1")).isEqualTo(429);
        assertThat(status(f, "/actuator/health", "1.1.1.1")).isEqualTo(200);   // fora de /api
    }
}
