package br.com.bikinho.api.enderecos;

import br.com.bikinho.api.comum.ApiException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/**
 * CEP → endereço (ViaCEP) + coordenada (geocoder). Cada CEP é consultado uma vez e fica em cep_geo; um CEP que o geocoder
 * não achou fica sem coordenada e é tentado de novo depois de 30 dias.
 */
@Service
public class EnderecoService {

    private static final Logger log = LoggerFactory.getLogger(EnderecoService.class);

    private final JdbcClient jdbc;
    private final Geocodificador geo;
    private final RestClient viaCep;

    EnderecoService(JdbcClient jdbc, Geocodificador geo, @Value("${bikinho.geo.viacep-url:https://viacep.com.br}") String viaCepUrl) {
        this.jdbc = jdbc;
        this.geo = geo;
        this.viaCep = RestClient.builder().baseUrl(viaCepUrl).build();
    }

    /** precisao: "rua", "bairro" ou "cidade" (quão perto a coordenada está do CEP); lat/lng nulos se não foi possível achar. */
    public record Endereco(String cep, String logradouro, String bairro, String cidade, String uf, Double lat, Double lng,
                           String precisao) {}

    public record Local(String bairro, String cidade, String uf, String cep) {}

    public Endereco porCep(String cepInformado) {
        String cep = cepInformado.replaceAll("\\D", "");
        if (cep.length() != 8) {
            throw ApiException.invalido("cep_invalido", "O CEP tem 8 números.");
        }
        Optional<Endereco> guardado = jdbc.sql("""
                SELECT cep, logradouro, bairro, cidade, uf, lat, lng, precisao FROM cep_geo
                WHERE cep = ? AND (lat IS NOT NULL OR consultado_em > now() - interval '30 days')
                """).param(cep).query((rs, i) -> new Endereco(rs.getString("cep"), rs.getString("logradouro"), rs.getString("bairro"),
                        rs.getString("cidade"), rs.getString("uf"), (Double) rs.getObject("lat"), (Double) rs.getObject("lng"),
                        rs.getString("precisao"))).optional();
        if (guardado.isPresent()) return guardado.get();

        JsonNode v = consultarViaCep(cep);
        String logradouro = vazioNulo(v.path("logradouro").asString(""));
        String bairro = vazioNulo(v.path("bairro").asString(""));
        String cidade = v.path("localidade").asString("");
        String uf = v.path("uf").asString("");
        var ponto = geo.buscar(logradouro, bairro, cidade, uf);
        var e = new Endereco(cep, logradouro, bairro, cidade, uf, ponto.map(Geocodificador.Ponto::lat).orElse(null),
                ponto.map(Geocodificador.Ponto::lng).orElse(null), ponto.map(Geocodificador.Ponto::precisao).orElse(null));
        jdbc.sql("""
                INSERT INTO cep_geo (cep, logradouro, bairro, cidade, uf, lat, lng, precisao) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (cep) DO UPDATE SET logradouro = excluded.logradouro, bairro = excluded.bairro, cidade = excluded.cidade,
                  uf = excluded.uf, lat = excluded.lat, lng = excluded.lng, precisao = excluded.precisao, consultado_em = now()
                """).params(cep, cortar(logradouro, 160), cortar(bairro, 60), cortar(cidade, 60), uf, e.lat(), e.lng(), e.precisao())
                .update();
        return e;
    }

    /** Coordenada do GPS → bairro e cidade, para preencher o formulário. Vazio se o geocoder não souber. */
    public Optional<Local> porCoordenada(double lat, double lng) {
        return geo.reverso(lat, lng).map(l -> new Local(l.bairro(), l.cidade(), l.uf(), l.cep()));
    }

    private JsonNode consultarViaCep(String cep) {
        JsonNode v;
        try {
            v = viaCep.get().uri("/ws/{cep}/json/", cep).retrieve().body(JsonNode.class);
        } catch (RuntimeException e) {
            log.warn("ViaCEP falhou para {}: {}", cep, e.getMessage());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "cep_indisponivel",
                    "Não conseguimos consultar o CEP agora. Tente de novo ou use sua localização.");
        }
        if (v == null || v.path("erro").asBoolean(false) || v.path("erro").asString("").equals("true") || !v.hasNonNull("localidade")) {
            throw new ApiException(HttpStatus.NOT_FOUND, "cep_nao_encontrado", "CEP não encontrado. Confira os números.");
        }
        return v;
    }

    private static String vazioNulo(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String cortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
