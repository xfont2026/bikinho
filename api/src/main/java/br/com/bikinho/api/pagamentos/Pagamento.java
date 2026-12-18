package br.com.bikinho.api.pagamentos;

import jakarta.persistence.Column;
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
    private UUID recebedorId;
    private String checkoutUrl;
    @Column(name = "pix_copia_e_cola")
    private String pixCopiaECola;
    private String pixQrBase64;
    private Instant pixExpiraEm;
    private String modalidade;
    @Enumerated(EnumType.STRING)
    private Status status;
    private Instant criadoEm;
    private Instant atualizadoEm;

    protected Pagamento() {}

    Pagamento(UUID bicoId, UUID recebedorId, String provedor, long valorTotal, long comissao, long repasse) {
        this.id = UUID.randomUUID();
        this.bicoId = bicoId;
        this.recebedorId = recebedorId;
        this.provedor = provedor;
        this.valorTotalCentavos = valorTotal;
        this.comissaoCentavos = comissao;
        this.repasseCentavos = repasse;
        this.status = Status.PENDENTE;
        this.criadoEm = Instant.now();
        this.atualizadoEm = criadoEm;
    }

    void registrar(PagamentoGateway.Cobranca c) {
        this.idExterno = c.idExterno();
        this.checkoutUrl = c.checkoutUrl();
        this.pixCopiaECola = c.pixCopiaECola();
        this.pixQrBase64 = c.pixQrBase64();
        this.pixExpiraEm = c.pixExpiraEm();
        this.modalidade = c.modalidade();
    }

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
    public UUID getRecebedorId() { return recebedorId; }
    public String getCheckoutUrl() { return checkoutUrl; }
    public String getPixCopiaECola() { return pixCopiaECola; }
    public String getPixQrBase64() { return pixQrBase64; }
    public Instant getPixExpiraEm() { return pixExpiraEm; }
    public String getModalidade() { return modalidade; }
}
