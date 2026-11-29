package br.com.bikinho.api.pagamentos;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pagamento")
public class Pagamento {

    public enum Status { PENDENTE, RETIDO, LIBERADO, ESTORNADO, FALHOU }

    @Id
    private UUID id;
    private UUID bicoId;
    private String provedor;
    private String idExterno;
    private long valorTotalCentavos;
    private long comissaoCentavos;
    private long repasseCentavos;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant criadoEm;
    private Instant atualizadoEm;

    protected Pagamento() {}

    Pagamento(UUID bicoId, String provedor, long valorTotal, long comissao, long repasse) {
        this.id = UUID.randomUUID();
        this.bicoId = bicoId;
        this.provedor = provedor;
        this.valorTotalCentavos = valorTotal;
        this.comissaoCentavos = comissao;
        this.repasseCentavos = repasse;
        this.status = Status.PENDENTE;
        this.criadoEm = Instant.now();
        this.atualizadoEm = criadoEm;
    }

    void registrarExterno(String idExterno) { this.idExterno = idExterno; }

    void mudar(Status s) {
        this.status = s;
        this.atualizadoEm = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getBicoId() { return bicoId; }
    public String getProvedor() { return provedor; }
    public String getIdExterno() { return idExterno; }
    public long getValorTotalCentavos() { return valorTotalCentavos; }
    public long getComissaoCentavos() { return comissaoCentavos; }
    public long getRepasseCentavos() { return repasseCentavos; }
    public Status getStatus() { return status; }
}
