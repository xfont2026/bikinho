package br.com.bikinho.api.catalogo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "categoria")
public class Categoria {

    @Id
    private String id;
    private String nome;
    private String unidade;
    private long precoUnidadeCentavos;
    private long minimoCentavos;
    private boolean ativa = true;
    private String exemplos;
    private int ordem = 100;
    /** Título que junta categorias na tela, ex.: "Construção e manutenção". */
    private String grupo = "Outros serviços";

    protected Categoria() {}

    public Categoria(String id, String nome, String unidade, long precoUnidadeCentavos, long minimoCentavos, String exemplos) {
        this.id = id;
        atualizar(nome, unidade, precoUnidadeCentavos, minimoCentavos, exemplos, true);
    }

    /** Grupo e ordem são opcionais: nulos mantêm o que já está gravado. */
    public void organizar(String grupo, Integer ordem) {
        if (grupo != null && !grupo.isBlank()) this.grupo = grupo.trim();
        if (ordem != null) this.ordem = ordem;
    }

    public void atualizar(String nome, String unidade, long precoUnidadeCentavos, long minimoCentavos, String exemplos, boolean ativa) {
        this.nome = nome;
        this.exemplos = exemplos;
        this.unidade = unidade;
        this.precoUnidadeCentavos = precoUnidadeCentavos;
        this.minimoCentavos = minimoCentavos;
        this.ativa = ativa;
    }

    public String getId() { return id; }
    public String getNome() { return nome; }
    public String getUnidade() { return unidade; }
    public long getPrecoUnidadeCentavos() { return precoUnidadeCentavos; }
    public long getMinimoCentavos() { return minimoCentavos; }
    public boolean isAtiva() { return ativa; }
    public String getExemplos() { return exemplos; }
    public int getOrdem() { return ordem; }
    public String getGrupo() { return grupo; }
}
