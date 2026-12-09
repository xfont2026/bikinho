package br.com.bikinho.api.enderecos;

import java.util.Optional;

/** Endereço → coordenada e coordenada → bairro. Implementações: "nominatim" (OpenStreetMap, padrão), "google" e "nenhum". */
public interface Geocodificador {

    /** Procura do mais preciso ao menos preciso (rua, depois bairro, depois cidade). */
    Optional<Ponto> buscar(String logradouro, String bairro, String cidade, String uf);

    Optional<Local> reverso(double lat, double lng);

    record Ponto(double lat, double lng, String precisao) {}

    record Local(String bairro, String cidade, String uf, String cep) {}
}
