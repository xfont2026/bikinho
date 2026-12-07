package br.com.bikinho.api.comum;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Freio por IP, em janelas de um minuto, antes de qualquer outra coisa (inclusive da autenticação). Protege as rotas
 * públicas de força bruta e de abuso; as do login são as mais apertadas. Contagem em memória: com várias instâncias da
 * API cada uma conta a sua parte, o que basta como primeira barreira (o proxy/CDN pode ter outra). Zero desliga a regra.
 *
 * <p>O IP vem de {@code getRemoteAddr()}, já resolvido do X-Forwarded-For pelo Spring
 * ({@code server.forward-headers-strategy}); por isso o proxy da frente precisa sobrescrever esse cabeçalho.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class LimiteRequisicoes extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LimiteRequisicoes.class);
    private static final int MAX_CHAVES = 100_000;

    record Janela(long minuto, AtomicInteger usados) {}

    private final int auth;
    private final int publicas;
    private final int geral;
    private final ConcurrentHashMap<String, Janela> janelas = new ConcurrentHashMap<>();
    LongSupplier relogio = System::currentTimeMillis;

    public LimiteRequisicoes(@Value("${bikinho.limites.auth-por-minuto:30}") int auth,
                             @Value("${bikinho.limites.publicas-por-minuto:60}") int publicas,
                             @Value("${bikinho.limites.geral-por-minuto:300}") int geral) {
        this.auth = auth;
        this.publicas = publicas;
        this.geral = geral;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String uri = req.getRequestURI();
        if (!uri.startsWith("/api/")) {
            chain.doFilter(req, res);
            return;
        }
        String grupo;
        int teto;
        if (uri.startsWith("/api/v1/auth/")) {
            grupo = "auth";
            teto = auth;
        } else if (uri.startsWith("/api/v1/estimativas") || uri.startsWith("/api/v1/webhooks/") || uri.startsWith("/api/v1/categorias")) {
            grupo = "pub";
            teto = publicas;
        } else {
            grupo = "api";
            teto = geral;
        }
        if (teto > 0 && !permitir(grupo + "|" + req.getRemoteAddr(), teto)) {
            log.warn("Limite de requisições ({}) atingido por {} em {}", grupo, req.getRemoteAddr(), uri);
            res.setStatus(429);
            res.setHeader("Retry-After", "60");
            res.setContentType("application/problem+json");
            res.setCharacterEncoding("UTF-8");
            res.getWriter().write("""
                    {"type":"about:blank","title":"Too Many Requests","status":429,\
                    "detail":"Muitas requisições em pouco tempo. Espere um minuto e tente de novo.","codigo":"muitas_requisicoes"}""");
            return;
        }
        chain.doFilter(req, res);
    }

    boolean permitir(String chave, int teto) {
        long minuto = relogio.getAsLong() / 60_000;
        if (janelas.size() > MAX_CHAVES) {
            janelas.entrySet().removeIf(e -> e.getValue().minuto() < minuto);
        }
        Janela j = janelas.compute(chave, (k, atual) -> atual == null || atual.minuto() != minuto
                ? new Janela(minuto, new AtomicInteger()) : atual);
        return j.usados().incrementAndGet() <= teto;
    }
}
