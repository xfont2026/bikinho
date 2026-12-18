package br.com.bikinho.api.prestadores;

import br.com.bikinho.api.catalogo.CatalogoService;
import br.com.bikinho.api.comum.ApiException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrestadorService {

    private final PrestadorAreaRepository areas;
    private final CatalogoService catalogo;
    private final JdbcClient jdbc;

    PrestadorService(PrestadorAreaRepository areas, CatalogoService catalogo, JdbcClient jdbc) {
        this.areas = areas;
        this.catalogo = catalogo;
        this.jdbc = jdbc;
    }

    @Transactional
    public PrestadorArea definirArea(UUID prestador, double lat, double lng, BigDecimal raioKm, String cep, String bairro, String cidade) {
        PrestadorArea a = areas.findById(prestador).orElseGet(() -> new PrestadorArea(prestador));
        a.atualizar(lat, lng, raioKm, cep, bairro, cidade);
        return areas.save(a);
    }

    @Transactional
    public List<String> definirHabilidades(UUID prestador, Set<String> categorias) {
        categorias.forEach(catalogo::categoriaAtiva);
        jdbc.sql("DELETE FROM prestador_habilidade WHERE usuario_id = ?").param(prestador).update();
        for (String c : categorias) {
            jdbc.sql("INSERT INTO prestador_habilidade (usuario_id, categoria_id) VALUES (?, ?)").param(prestador).param(c).update();
        }
        return habilidades(prestador);
    }

    /** Máximo de profissões por prestador: o bastante para quem faz de tudo, sem virar lista de tudo. */
    public static final int MAX_PROFISSOES = 15;

    /**
     * Troca as profissões do prestador. As habilidades (categorias) passam a ser exatamente as categorias dessas
     * profissões, porque é por elas que o raio, o filtro "só minhas habilidades" e o aviso de bico novo funcionam.
     * Lista vazia não apaga as habilidades: quem ainda usa só categorias (versões antigas do app) não perde nada.
     */
    @Transactional
    public List<String> definirProfissoes(UUID prestador, Set<String> ids) {
        if (ids.size() > MAX_PROFISSOES) {
            throw ApiException.invalido("profissoes_demais", "Escolha até " + MAX_PROFISSOES + " profissões.");
        }
        var escolhidas = ids.stream().map(catalogo::profissaoAtiva).toList();
        jdbc.sql("DELETE FROM prestador_profissao WHERE usuario_id = ?").param(prestador).update();
        for (var p : escolhidas) {
            jdbc.sql("INSERT INTO prestador_profissao (usuario_id, profissao_id) VALUES (?, ?)").param(prestador).param(p.getId()).update();
        }
        if (!escolhidas.isEmpty()) {
            definirHabilidades(prestador, new java.util.TreeSet<>(escolhidas.stream().map(p -> p.getCategoriaId()).toList()));
        }
        return profissoes(prestador);
    }

    @Transactional(readOnly = true)
    public List<String> profissoes(UUID prestador) {
        return jdbc.sql("SELECT profissao_id FROM prestador_profissao WHERE usuario_id = ? ORDER BY profissao_id")
                .param(prestador).query(String.class).list();
    }

    @Transactional(readOnly = true)
    public Optional<PrestadorArea> area(UUID prestador) {
        return areas.findById(prestador);
    }

    @Transactional(readOnly = true)
    public List<String> habilidades(UUID prestador) {
        return jdbc.sql("SELECT categoria_id FROM prestador_habilidade WHERE usuario_id = ? ORDER BY categoria_id")
                .param(prestador).query(String.class).list();
    }

    public record Reputacao(Double media, int avaliacoes) {}

    @Transactional(readOnly = true)
    public Reputacao reputacao(UUID usuario) {
        return jdbc.sql("SELECT round(avg(nota)::numeric, 1)::float8 AS media, count(*)::int AS n FROM avaliacao WHERE avaliado_id = ?")
                .param(usuario)
                .query((rs, i) -> new Reputacao(rs.getObject("media") == null ? null : rs.getDouble("media"), rs.getInt("n")))
                .single();
    }
}
