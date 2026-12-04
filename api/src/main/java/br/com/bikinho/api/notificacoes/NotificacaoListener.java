package br.com.bikinho.api.notificacoes;

import br.com.bikinho.api.bicos.Bico;
import br.com.bikinho.api.bicos.BicoRepository;
import br.com.bikinho.api.bicos.BicoStatusAlterado;
import br.com.bikinho.api.bicos.MatchService;
import br.com.bikinho.api.bicos.StatusBico;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Transforma mudanças de status do bico em push para o prestador. Roda só depois do commit, em outra thread:
 * se o envio falhar, o bico segue normalmente. Contratantes usam o portal e ainda não recebem push.
 */
@Component
class NotificacaoListener {

    private static final Logger log = LoggerFactory.getLogger(NotificacaoListener.class);
    private static final Locale BR = Locale.of("pt", "BR");

    private final BicoRepository bicos;
    private final MatchService match;
    private final DispositivoService dispositivos;
    private final PushSender push;
    private final JdbcClient jdbc;
    private final AvisoBicosNovos avisos;

    NotificacaoListener(BicoRepository bicos, MatchService match, DispositivoService dispositivos, PushSender push, JdbcClient jdbc,
                        AvisoBicosNovos avisos) {
        this.avisos = avisos;
        this.bicos = bicos;
        this.match = match;
        this.dispositivos = dispositivos;
        this.push = push;
        this.jdbc = jdbc;
    }

    @Async
    @TransactionalEventListener
    void aoMudarBico(BicoStatusAlterado e) {
        try {
            bicos.findById(e.bicoId()).ifPresent(b -> notificar(e, b));
        } catch (RuntimeException ex) {
            log.warn("Falha ao notificar bico {} {} → {}: {}", e.bicoId(), e.de(), e.para(), ex.getMessage());
        }
    }

    private void notificar(BicoStatusAlterado e, Bico b) {
        String titulo = "“" + b.getTitulo() + "”";
        String recebe = reais(b.split().prestadorRecebeCentavos());

        if (e.de() == null && e.para() == StatusBico.ABERTO) {
            avisarPrestadoresNoRaio(b, recebe);
        } else if (e.para() == StatusBico.ACEITO) {
            enviar(Set.of(b.getPrestadorId()), new Push("Pagamento garantido, pode ir",
                    titulo + " está confirmado. O endereço e o WhatsApp do contratante já estão no app.", dados("trabalhos", b)));
        } else if (e.para() == StatusBico.PAGO) {
            enviar(Set.of(b.getPrestadorId()), new Push("Dinheiro liberado",
                    "Você recebeu " + recebe + " por " + titulo + ".", dados("trabalhos", b)));
        } else if (e.de() == StatusBico.AGUARDANDO_PAGAMENTO && e.para() == StatusBico.CANCELADO) {
            enviar(Set.of(b.getPrestadorId()), new Push("Bico cancelado",
                    "O contratante cancelou " + titulo + " antes do pagamento.", dados("perto", b)));
        } else if (e.de() == StatusBico.AGUARDANDO_PAGAMENTO && e.para() == StatusBico.ABERTO) {
            // o prestador já foi desvinculado; quem reservou está no histórico
            UUID reservou = quemReservou(b.getId());
            if (reservou != null && !reservou.equals(e.autorId())) {
                enviar(Set.of(reservou), new Push("O contratante seguiu sem você",
                        titulo + " voltou a ficar aberto. Veja outros bicos perto de você.", dados("perto", b)));
            }
        }
    }

    /** Bico novo: avisa quem tem a habilidade, ou quem ainda não marcou nenhuma (para não perder nada), respeitando silêncio e intervalo. */
    private void avisarPrestadoresNoRaio(Bico b, String recebe) {
        var noRaio = match.prestadoresNoRaio(b.getLat(), b.getLng(), b.getCategoriaId());
        if (noRaio.isEmpty()) return;
        Set<UUID> comHabilidades = Set.copyOf(jdbc.sql("SELECT DISTINCT usuario_id FROM prestador_habilidade WHERE usuario_id IN (:u)")
                .param("u", noRaio.stream().map(MatchService.PrestadorNoRaio::prestadorId).toList())
                .query(UUID.class).list());
        for (var p : noRaio) {
            if (!p.temHabilidade() && comHabilidades.contains(p.prestadorId())) continue;
            avisos.bicoNovo(p.prestadorId(), b.getId(), b.getTitulo(), recebe, p.distanciaKm());
        }
    }

    private UUID quemReservou(UUID bico) {
        return jdbc.sql("""
                SELECT autor_id FROM bico_evento WHERE bico_id = :b AND para_status = 'AGUARDANDO_PAGAMENTO'
                ORDER BY quando DESC, id DESC LIMIT 1
                """).param("b", bico).query(UUID.class).optional().orElse(null);
    }

    private void enviar(Collection<UUID> usuarios, Push p) {
        List<String> tokens = dispositivos.tokens(usuarios.stream().filter(Objects::nonNull).toList());
        if (tokens.isEmpty()) return;
        List<String> invalidos = push.enviar(tokens, p);
        dispositivos.descartar(invalidos);
    }

    private static Map<String, String> dados(String tela, Bico b) {
        return Map.of("tela", tela, "bicoId", b.getId().toString());
    }

    static String reais(long centavos) {
        return "R$ " + String.format(BR, "%,.2f", centavos / 100.0);
    }

    static String km(double km) {
        return km < 1 ? "menos de 1 km" : String.format(BR, "%.1f km", km);
    }
}
