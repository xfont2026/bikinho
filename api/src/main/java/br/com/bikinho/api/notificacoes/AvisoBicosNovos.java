package br.com.bikinho.api.notificacoes;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Avisos de bico novo sem virar spam: cada prestador recebe no máximo um a cada intervalo, nada no horário de silêncio,
 * e o que ficou retido chega depois como um resumo ("3 bicos novos perto de você"). Avisos de pagamento não passam
 * por aqui: esses chegam sempre.
 */
@Service
public class AvisoBicosNovos {

    private static final Logger log = LoggerFactory.getLogger(AvisoBicosNovos.class);

    /** Preferências efetivas (já com o padrão aplicado). Silêncio nulo = sem silêncio. */
    public record Preferencias(boolean bicosNovos, Integer silencioInicio, Integer silencioFim) {}

    private final JdbcClient jdbc;
    private final DispositivoService dispositivos;
    private final PushSender push;
    private final Duration intervalo;
    private final Integer[] silencioPadrao;
    private final ZoneId fuso;
    Clock relogio = Clock.systemUTC();

    AvisoBicosNovos(JdbcClient jdbc, DispositivoService dispositivos, PushSender push,
                    @Value("${bikinho.push.intervalo-bicos-novos:15m}") Duration intervalo,
                    @Value("${bikinho.push.silencio-padrao:22-7}") String silencioPadrao,
                    @Value("${bikinho.push.fuso:America/Sao_Paulo}") String fuso) {
        this.jdbc = jdbc;
        this.dispositivos = dispositivos;
        this.push = push;
        this.intervalo = intervalo;
        this.fuso = ZoneId.of(fuso);
        if (silencioPadrao == null || silencioPadrao.isBlank()) {
            this.silencioPadrao = new Integer[] {null, null};
        } else {
            String[] p = silencioPadrao.split("-");
            this.silencioPadrao = new Integer[] {Integer.valueOf(p[0].strip()), Integer.valueOf(p[1].strip())};
        }
    }

    public Preferencias preferencias(UUID usuario) {
        return jdbc.sql("SELECT bicos_novos, silencio_inicio, silencio_fim, personalizado FROM preferencia_aviso WHERE usuario_id = :u")
                .param("u", usuario)
                .query((rs, i) -> rs.getBoolean("personalizado")
                        ? new Preferencias(rs.getBoolean("bicos_novos"), rs.getObject("silencio_inicio", Integer.class),
                                rs.getObject("silencio_fim", Integer.class))
                        : new Preferencias(rs.getBoolean("bicos_novos"), silencioPadrao[0], silencioPadrao[1]))
                .optional()
                .orElse(new Preferencias(true, silencioPadrao[0], silencioPadrao[1]));
    }

    public void salvar(UUID usuario, Preferencias p) {
        jdbc.sql("""
                INSERT INTO preferencia_aviso (usuario_id, bicos_novos, silencio_inicio, silencio_fim, personalizado)
                VALUES (:u, :b, :i, :f, true)
                ON CONFLICT (usuario_id) DO UPDATE SET bicos_novos = :b, silencio_inicio = :i, silencio_fim = :f, personalizado = true
                """).param("u", usuario).param("b", p.bicosNovos()).param("i", p.silencioInicio()).param("f", p.silencioFim()).update();
    }

    /** Um prestador no raio de um bico recém-publicado: avisa agora, ou guarda para o resumo. */
    void bicoNovo(UUID prestador, UUID bico, String titulo, String recebe, double distanciaKm) {
        Preferencias p = preferencias(prestador);
        if (!p.bicosNovos()) return;
        if (emSilencio(p) || !reservarEnvio(prestador)) {
            jdbc.sql("INSERT INTO aviso_pendente (usuario_id, bico_id, distancia_km) VALUES (:u, :b, :d) ON CONFLICT DO NOTHING")
                    .param("u", prestador).param("b", bico).param("d", distanciaKm).update();
            return;
        }
        enviar(prestador, new Push("Bico novo a " + NotificacaoListener.km(distanciaKm), titulo + " · " + recebe + " para você",
                Map.of("tela", "perto", "bicoId", bico.toString())));
    }

    /** Resumo do que ficou retido, para quem saiu do silêncio e já passou do intervalo. */
    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    public void enviarResumos() {
        List<UUID> comPendentes = jdbc.sql("SELECT DISTINCT usuario_id FROM aviso_pendente").query(UUID.class).list();
        for (UUID u : comPendentes) {
            try {
                resumir(u);
            } catch (RuntimeException e) {
                log.warn("Falha no resumo de avisos de {}: {}", u, e.getMessage());
            }
        }
    }

    private void resumir(UUID usuario) {
        Preferencias p = preferencias(usuario);
        if (!p.bicosNovos()) {
            limparPendentes(usuario);
            return;
        }
        if (emSilencio(p)) return;
        // só os que ainda estão abertos e não são do próprio prestador
        record Pendente(UUID bico, String titulo, double km) {}
        List<Pendente> abertos = jdbc.sql("""
                SELECT b.id, b.titulo, a.distancia_km FROM aviso_pendente a JOIN bico b ON b.id = a.bico_id
                WHERE a.usuario_id = :u AND b.status = 'ABERTO' AND b.fornecedor_id <> :u
                ORDER BY a.distancia_km
                """).param("u", usuario)
                .query((rs, i) -> new Pendente(rs.getObject("id", UUID.class), rs.getString("titulo"), rs.getDouble("distancia_km")))
                .list();
        if (abertos.isEmpty()) {
            limparPendentes(usuario);
            return;
        }
        if (!reservarEnvio(usuario)) return;
        limparPendentes(usuario);
        Pendente perto = abertos.getFirst();
        Push resumo = abertos.size() == 1
                ? new Push("Bico novo a " + NotificacaoListener.km(perto.km()), perto.titulo() + " · veja quanto paga no app",
                        Map.of("tela", "perto", "bicoId", perto.bico().toString()))
                : new Push(abertos.size() + " bicos novos perto de você",
                        "O mais perto: " + perto.titulo() + ", a " + NotificacaoListener.km(perto.km()) + ".", Map.of("tela", "perto"));
        enviar(usuario, resumo);
    }

    private void limparPendentes(UUID usuario) {
        jdbc.sql("DELETE FROM aviso_pendente WHERE usuario_id = :u").param("u", usuario).update();
    }

    /**
     * Marca o envio de agora se o último aviso já passou do intervalo. Atômico: dois bicos publicados ao mesmo tempo
     * (ou duas instâncias da API) não mandam dois avisos.
     */
    private boolean reservarEnvio(UUID usuario) {
        var agora = relogio.instant();
        return jdbc.sql("""
                INSERT INTO preferencia_aviso (usuario_id, ultimo_aviso_em) VALUES (:u, :agora)
                ON CONFLICT (usuario_id) DO UPDATE SET ultimo_aviso_em = :agora
                WHERE preferencia_aviso.ultimo_aviso_em IS NULL OR preferencia_aviso.ultimo_aviso_em <= :limite
                RETURNING usuario_id
                """).param("u", usuario).param("agora", java.sql.Timestamp.from(agora))
                .param("limite", java.sql.Timestamp.from(agora.minus(intervalo)))
                .query(UUID.class).optional().isPresent();
    }

    private boolean emSilencio(Preferencias p) {
        return emSilencio(p.silencioInicio(), p.silencioFim(), relogio.instant().atZone(fuso).getHour());
    }

    /** Intervalo [inicio, fim) em horas; atravessa a meia-noite quando inicio > fim (22 → 7). */
    static boolean emSilencio(Integer inicio, Integer fim, int hora) {
        if (inicio == null || fim == null || inicio.equals(fim)) return false;
        return inicio < fim ? hora >= inicio && hora < fim : hora >= inicio || hora < fim;
    }

    private void enviar(UUID usuario, Push p) {
        List<String> tokens = dispositivos.tokens(List.of(usuario));
        if (tokens.isEmpty()) return;
        dispositivos.descartar(push.enviar(tokens, p));
    }
}
