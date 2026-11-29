package br.com.bikinho.api.contas;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refresh_token")
class RefreshToken {

    @Id
    UUID id;
    UUID usuarioId;
    UUID familia;
    String hash;
    Instant expiraEm;
    Instant revogadoEm;
    Instant criadoEm;

    protected RefreshToken() {}

    RefreshToken(UUID usuarioId, UUID familia, String hash, Instant expiraEm) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.familia = familia;
        this.hash = hash;
        this.expiraEm = expiraEm;
        this.criadoEm = Instant.now();
    }
}
