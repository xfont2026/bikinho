package br.com.bikinho.api.bicos;

import br.com.bikinho.api.comum.Dinheiro;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "bico")
public class Bico {

    @Id
    private UUID id;
    private UUID fornecedorId;
    private UUID prestadorId;
    private String categoriaId;
    /** Opcional: o que exatamente o contratante procura (ex.: eletricista dentro de "Elétrica"). */
    private String profissaoId;
    private String titulo;
    private String descricao;
    private BigDecimal quantidade;
    private int ajustePct;
    private long valorCentavos;
    private BigDecimal comissaoPrestadorPct;
    private BigDecimal taxaContratantePct;
    private double lat;
    private double lng;
    private String cep;
    private String bairro;
    private String cidade;
    private String endereco;
    private LocalDate data;
    @Enumerated(EnumType.STRING)
    private StatusBico status;
    private Instant concluidoEm;
    private Instant criadoEm;
    private Instant atualizadoEm;
    @Version
    private long versao;

    protected Bico() {}

    Bico(UUID fornecedorId, String categoriaId, String titulo, String descricao, BigDecimal quantidade, int ajustePct,
         long valorCentavos, BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct,
         double lat, double lng, String cep, String bairro, String cidade, String endereco, LocalDate data, String profissaoId) {
        this.id = UUID.randomUUID();
        this.fornecedorId = fornecedorId;
        this.categoriaId = categoriaId;
        this.profissaoId = profissaoId;
        this.titulo = titulo;
        this.descricao = descricao;
        this.quantidade = quantidade;
        this.ajustePct = ajustePct;
        this.valorCentavos = valorCentavos;
        this.comissaoPrestadorPct = comissaoPrestadorPct;
        this.taxaContratantePct = taxaContratantePct;
        this.lat = lat;
        this.lng = lng;
        this.cep = cep;
        this.bairro = bairro;
        this.cidade = cidade;
        this.endereco = endereco;
        this.data = data;
        this.status = StatusBico.ABERTO;
        this.criadoEm = Instant.now();
        this.atualizadoEm = this.criadoEm;
    }

    void mudarStatus(StatusBico novo) {
        this.status = novo;
        this.atualizadoEm = Instant.now();
        if (novo == StatusBico.CONCLUIDO) {
            this.concluidoEm = this.atualizadoEm;
        }
    }

    void reservarPara(UUID prestador) { this.prestadorId = prestador; }

    void liberarPrestador() { this.prestadorId = null; }

    /** Split calculado com as taxas gravadas no bico, nunca com as taxas atuais. */
    public Dinheiro.Split split() {
        return Dinheiro.split(valorCentavos, comissaoPrestadorPct, taxaContratantePct);
    }

    public boolean doFornecedor(UUID u) { return fornecedorId.equals(u); }

    public boolean doPrestador(UUID u) { return u != null && u.equals(prestadorId); }

    public UUID getId() { return id; }
    public UUID getFornecedorId() { return fornecedorId; }
    public UUID getPrestadorId() { return prestadorId; }
    public String getCategoriaId() { return categoriaId; }
    public String getProfissaoId() { return profissaoId; }
    public String getTitulo() { return titulo; }
    public String getDescricao() { return descricao; }
    public BigDecimal getQuantidade() { return quantidade; }
    public int getAjustePct() { return ajustePct; }
    public long getValorCentavos() { return valorCentavos; }
    public BigDecimal getComissaoPrestadorPct() { return comissaoPrestadorPct; }
    public BigDecimal getTaxaContratantePct() { return taxaContratantePct; }
    public double getLat() { return lat; }
    public double getLng() { return lng; }
    public String getCep() { return cep; }
    public String getBairro() { return bairro; }
    public String getCidade() { return cidade; }
    public String getEndereco() { return endereco; }
    public LocalDate getData() { return data; }
    public StatusBico getStatus() { return status; }
    public Instant getConcluidoEm() { return concluidoEm; }
    public Instant getCriadoEm() { return criadoEm; }
}
