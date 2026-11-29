package br.com.bikinho.api.prestadores;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Base e raio do prestador. A coluna geography "base" é gerada pelo banco a partir de lat/lng. */
@Entity
@Table(name = "prestador_area")
public class PrestadorArea {

    @Id
    private UUID usuarioId;
    private double lat;
    private double lng;
    private BigDecimal raioKm;
    private String cep;
    private String bairro;
    private String cidade;
    private Instant atualizadoEm;

    protected PrestadorArea() {}

    public PrestadorArea(UUID usuarioId) {
        this.usuarioId = usuarioId;
    }

    public void atualizar(double lat, double lng, BigDecimal raioKm, String cep, String bairro, String cidade) {
        this.lat = lat;
        this.lng = lng;
        this.raioKm = raioKm;
        this.cep = cep;
        this.bairro = bairro;
        this.cidade = cidade;
        this.atualizadoEm = Instant.now();
    }

    public UUID getUsuarioId() { return usuarioId; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public BigDecimal getRaioKm() { return raioKm; }
    public String getCep() { return cep; }
    public String getBairro() { return bairro; }
    public String getCidade() { return cidade; }
}
