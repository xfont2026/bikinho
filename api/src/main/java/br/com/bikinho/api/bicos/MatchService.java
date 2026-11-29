package br.com.bikinho.api.bicos;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Consultas espaciais no PostGIS (distância em linha reta, índice GiST em bico.local e prestador_area.base). */
@Service
public class MatchService {

    private final JdbcClient jdbc;

    MatchService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public record BicoProximo(UUID bicoId, double distanciaKm) {}

    public record PrestadorNoRaio(UUID prestadorId, String nome, double distanciaKm, boolean temHabilidade) {}

    public boolean dentroDoRaio(UUID prestador, UUID bico) {
        return jdbc.sql("""
                SELECT EXISTS (
                  SELECT 1 FROM bico b JOIN prestador_area a ON a.usuario_id = :p
                  WHERE b.id = :b AND ST_DWithin(b.local, a.base, a.raio_km::float8 * 1000))
                """).param("p", prestador).param("b", bico).query(Boolean.class).single();
    }

    public Optional<Double> distanciaKm(UUID prestador, UUID bico) {
        return jdbc.sql("""
                SELECT ST_Distance(b.local, a.base) / 1000 FROM bico b JOIN prestador_area a ON a.usuario_id = :p WHERE b.id = :b
                """).param("p", prestador).param("b", bico).query(Double.class).optional();
    }

    /** Bicos abertos no raio do prestador, do mais perto para o mais longe. */
    public List<BicoProximo> proximos(UUID prestador, String categoria, boolean somenteHabilidades, int limite) {
        return jdbc.sql("""
                SELECT b.id, ST_Distance(b.local, a.base) / 1000 AS distancia_km
                FROM bico b
                JOIN prestador_area a ON a.usuario_id = :p
                WHERE b.status = 'ABERTO'
                  AND b.fornecedor_id <> :p
                  AND ST_DWithin(b.local, a.base, a.raio_km::float8 * 1000)
                  AND (CAST(:cat AS varchar) IS NULL OR b.categoria_id = :cat)
                  AND (NOT :hab OR b.categoria_id IN (SELECT categoria_id FROM prestador_habilidade WHERE usuario_id = :p))
                ORDER BY distancia_km, b.criado_em DESC
                LIMIT :lim
                """)
                .param("p", prestador).param("cat", categoria).param("hab", somenteHabilidades).param("lim", limite)
                .query((rs, i) -> new BicoProximo(rs.getObject("id", UUID.class), rs.getDouble("distancia_km")))
                .list();
    }

    /** Abertos que existem mas ficam fora do raio — para o aviso "N bicos fora do seu raio". */
    public int abertosForaDoRaio(UUID prestador) {
        return jdbc.sql("""
                SELECT count(*) FROM bico b JOIN prestador_area a ON a.usuario_id = :p
                WHERE b.status = 'ABERTO' AND b.fornecedor_id <> :p
                  AND NOT ST_DWithin(b.local, a.base, a.raio_km::float8 * 1000)
                """).param("p", prestador).query(Integer.class).single();
    }

    /** Prestadores ativos cujo raio alcança o ponto: quem tem a habilidade primeiro, depois o mais perto. */
    public List<PrestadorNoRaio> prestadoresNoRaio(double lat, double lng, String categoria) {
        return jdbc.sql("""
                WITH ponto AS (SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography AS g)
                SELECT u.id, u.nome, ST_Distance(a.base, ponto.g) / 1000 AS distancia_km,
                       EXISTS (SELECT 1 FROM prestador_habilidade h WHERE h.usuario_id = u.id AND h.categoria_id = :cat) AS hab
                FROM prestador_area a
                JOIN usuario u ON u.id = a.usuario_id AND u.tipo = 'PRESTADOR' AND u.status = 'ATIVO'
                CROSS JOIN ponto
                WHERE ST_DWithin(a.base, ponto.g, a.raio_km::float8 * 1000)
                ORDER BY hab DESC, distancia_km
                """)
                .param("lat", lat).param("lng", lng).param("cat", categoria)
                .query((rs, i) -> new PrestadorNoRaio(rs.getObject("id", UUID.class), rs.getString("nome"),
                        rs.getDouble("distancia_km"), rs.getBoolean("hab")))
                .list();
    }
}
