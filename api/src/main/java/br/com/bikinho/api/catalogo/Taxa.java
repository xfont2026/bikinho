package br.com.bikinho.api.catalogo;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Histórico de taxas: cada mudança é uma nova linha; vale a mais recente já vigente. */
@Entity
@Table(name = "taxa")
public class Taxa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private BigDecimal comissaoPrestadorPct;
    private BigDecimal taxaContratantePct;
    private Instant vigenteDesde;
    private UUID criadoPor;

    protected Taxa() {}

    public Taxa(BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct, UUID criadoPor) {
        this.comissaoPrestadorPct = comissaoPrestadorPct;
        this.taxaContratantePct = taxaContratantePct;
        this.vigenteDesde = Instant.now();
        this.criadoPor = criadoPor;
    }

    public BigDecimal getComissaoPrestadorPct() { return comissaoPrestadorPct; }
    public BigDecimal getTaxaContratantePct() { return taxaContratantePct; }
    public Instant getVigenteDesde() { return vigenteDesde; }
}
