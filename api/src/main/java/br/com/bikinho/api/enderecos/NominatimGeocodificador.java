package br.com.bikinho.api.enderecos;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;
import tools.jackson.databind.JsonNode;

/**
 * Nominatim (OpenStreetMap). O servidor público aceita no máximo 1 requisição por segundo e pede um User-Agent que
 * identifique a aplicação: as chamadas são enfileiradas aqui, e o CEP fica guardado no banco depois da primeira consulta.
 * Com volume, troque por uma instância própria (bikinho.geo.nominatim-url) ou pelo Google.
 */
@Component
@ConditionalOnProperty(name = "bikinho.geo.geocoder", havingValue = "nominatim", matchIfMissing = true)
class NominatimGeocodificador implements Geocodificador {

    private static final Logger log = LoggerFactory.getLogger(NominatimGeocodificador.class);
    private static final long INTERVALO_MS = 1100;

    private final RestClient http;
    private long ultimaChamada;

    NominatimGeocodificador(@Value("${bikinho.geo.nominatim-url:https://nominatim.openstreetmap.org}") String url,
                            @Value("${bikinho.geo.user-agent:Bikinho/1.0}") String userAgent) {
        this.http = RestClient.builder().baseUrl(url).defaultHeader("User-Agent", userAgent)
                .defaultHeader("Accept-Language", "pt-BR").build();
    }

    @Override
    public Optional<Ponto> buscar(String logradouro, String bairro, String cidade, String uf) {
        if (logradouro != null && !logradouro.isBlank()) {
            var p = procurar(logradouro, cidade, uf, "rua");
            if (p.isPresent()) return p;
        }
        if (bairro != null && !bairro.isBlank()) {
            // bairro não é campo do Nominatim: vai como "rua" de busca livre, que costuma achar o polígono do bairro
            var p = procurar(bairro, cidade, uf, "bairro");
            if (p.isPresent()) return p;
        }
        return procurar(null, cidade, uf, "cidade");
    }

    private Optional<Ponto> procurar(String rua, String cidade, String uf, String precisao) {
        JsonNode r = chamar(u -> {
            var b = u.path("/search").queryParam("format", "jsonv2").queryParam("limit", 1).queryParam("countrycodes", "br")
                    .queryParam("city", cidade).queryParam("state", uf);
            if (rua != null) b.queryParam("street", rua);
            return b.build();
        });
        if (r == null || !r.isArray() || r.isEmpty()) return Optional.empty();
        JsonNode a = r.get(0);
        return Optional.of(new Ponto(a.path("lat").asDouble(), a.path("lon").asDouble(), precisao));
    }

    @Override
    public Optional<Local> reverso(double lat, double lng) {
        JsonNode r = chamar(u -> u.path("/reverse").queryParam("format", "jsonv2").queryParam("zoom", 16)
                .queryParam("addressdetails", 1).queryParam("lat", lat).queryParam("lon", lng).build());
        if (r == null || !r.has("address")) return Optional.empty();
        JsonNode a = r.get("address");
        String bairro = primeiro(a, "suburb", "neighbourhood", "quarter", "city_district");
        String cidade = primeiro(a, "city", "town", "village", "municipality");
        String uf = a.path("ISO3166-2-lvl4").asString("").replace("BR-", "");
        String cep = a.path("postcode").asString("").replaceAll("\\D", "");
        if (cidade == null) return Optional.empty();
        return Optional.of(new Local(bairro, cidade, uf.isBlank() ? null : uf, cep.length() == 8 ? cep : null));
    }

    private synchronized JsonNode chamar(java.util.function.Function<UriBuilder, java.net.URI> uri) {
        long espera = ultimaChamada + INTERVALO_MS - System.currentTimeMillis();
        try {
            if (espera > 0) Thread.sleep(espera);
            return http.get().uri(uri).retrieve().body(JsonNode.class);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (RuntimeException e) {
            log.warn("Nominatim falhou: {}", e.getMessage());
            return null;
        } finally {
            ultimaChamada = System.currentTimeMillis();
        }
    }

    private static String primeiro(JsonNode n, String... campos) {
        for (String c : campos) {
            if (n.hasNonNull(c) && !n.get(c).asString().isBlank()) return n.get(c).asString();
        }
        return null;
    }
}
