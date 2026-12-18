package br.com.bikinho.api.enderecos;

import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Sem geocodificação: o CEP ainda preenche rua, bairro e cidade; a coordenada vem do GPS. Útil nos testes. */
@Component
@ConditionalOnProperty(name = "bikinho.geo.geocoder", havingValue = "nenhum")
class NenhumGeocodificador implements Geocodificador {

    @Override
    public Optional<Ponto> buscar(String logradouro, String bairro, String cidade, String uf) { return Optional.empty(); }

    @Override
    public Optional<Local> reverso(double lat, double lng) { return Optional.empty(); }
}
