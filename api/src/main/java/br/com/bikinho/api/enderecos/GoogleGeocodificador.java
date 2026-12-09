package br.com.bikinho.api.enderecos;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** Google Geocoding API (pago por consulta, mais preciso no número da rua). Chave em BIKINHO_GEO_GOOGLE_KEY. */
@Component
@ConditionalOnProperty(name = "bikinho.geo.geocoder", havingValue = "google")
class GoogleGeocodificador implements Geocodificador {

    private static final Logger log = LoggerFactory.getLogger(GoogleGeocodificador.class);

    private final RestClient http;
    private final String chave;

    GoogleGeocodificador(@Value("${bikinho.geo.google-url:https://maps.googleapis.com}") String url,
                         @Value("${bikinho.geo.google-key:}") String chave) {
        if (chave.isBlank()) throw new IllegalStateException("Geocoder google sem BIKINHO_GEO_GOOGLE_KEY.");
        this.http = RestClient.builder().baseUrl(url).build();
        this.chave = chave;
    }

    @Override
    public Optional<Ponto> buscar(String logradouro, String bairro, String cidade, String uf) {
        String precisao = logradouro != null && !logradouro.isBlank() ? "rua" : bairro != null && !bairro.isBlank() ? "bairro" : "cidade";
        String endereco = String.join(", ", java.util.stream.Stream.of(logradouro, bairro, cidade, uf, "Brasil")
                .filter(s -> s != null && !s.isBlank()).toList());
        JsonNode r = chamar("address", endereco);
        if (r == null) return Optional.empty();
        JsonNode loc = r.path("results").path(0).path("geometry").path("location");
        if (!loc.has("lat")) return Optional.empty();
        return Optional.of(new Ponto(loc.path("lat").asDouble(), loc.path("lng").asDouble(), precisao));
    }

    @Override
    public Optional<Local> reverso(double lat, double lng) {
        JsonNode r = chamar("latlng", lat + "," + lng);
        if (r == null) return Optional.empty();
        String bairro = null, cidade = null, uf = null, cep = null;
        for (JsonNode c : r.path("results").path(0).path("address_components")) {
            var tipos = c.path("types").toString();
            if (bairro == null && (tipos.contains("sublocality_level_1") || tipos.contains("\"sublocality\""))) bairro = c.path("long_name").asString();
            if (tipos.contains("administrative_area_level_2")) cidade = c.path("long_name").asString();
            if (tipos.contains("administrative_area_level_1")) uf = c.path("short_name").asString();
            if (tipos.contains("postal_code")) cep = c.path("long_name").asString().replaceAll("\\D", "");
        }
        if (cidade == null) return Optional.empty();
        return Optional.of(new Local(bairro, cidade, uf, cep != null && cep.length() == 8 ? cep : null));
    }

    private JsonNode chamar(String campo, String valor) {
        try {
            JsonNode r = http.get().uri(u -> u.path("/maps/api/geocode/json").queryParam(campo, valor).queryParam("region", "br")
                    .queryParam("language", "pt-BR").queryParam("key", chave).build()).retrieve().body(JsonNode.class);
            if (r == null || !"OK".equals(r.path("status").asString())) return null;
            return r;
        } catch (RuntimeException e) {
            log.warn("Google Geocoding falhou: {}", e.getMessage());
            return null;
        }
    }
}
