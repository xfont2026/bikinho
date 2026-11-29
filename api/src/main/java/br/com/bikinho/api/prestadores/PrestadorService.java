package br.com.bikinho.api.prestadores;

import br.com.bikinho.api.catalogo.CatalogoService;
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
