package br.com.bikinho.api.contas;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "otp_codigo")
class OtpCodigo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String telefone;
    String codigoHash;
    Instant expiraEm;
    int tentativas;
    boolean usado;
    Instant criadoEm;
    String ip;

    protected OtpCodigo() {}

    OtpCodigo(String telefone, String ip, String codigoHash, Instant expiraEm) {
        this.telefone = telefone;
        this.ip = ip;
        this.codigoHash = codigoHash;
        this.expiraEm = expiraEm;
        this.criadoEm = Instant.now();
    }
}
