package br.com.bikinho.api.catalogo;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * O que o prestador faz e o que o contratante procura (ex.: Eletricista). Pertence a uma categoria, que continua
 * definindo preço, raio e aviso de bico novo. Criada e editada pelo admin.
 */
@Entity
@Table(name = "profissao")
public class Profissao {

    @Id
    private String id;
    private String nome;
    private String categoriaId;
    private int ordem = 100;
    private boolean ativa = true;

    protected Profissao() {}

    public Profissao(String id, String nome, String categoriaId, int ordem) {
        this.id = id;
        atualizar(nome, categoriaId, ordem, true);
    }

    public void atualizar(String nome, String categoriaId, int ordem, boolean ativa) {
        this.nome = nome.trim();
        this.categoriaId = categoriaId;
        this.ordem = ordem;
        this.ativa = ativa;
    }

    public String getId() { return id; }
    public String getNome() { return nome; }
    public String getCategoriaId() { return categoriaId; }
    public int getOrdem() { return ordem; }
    public boolean isAtiva() { return ativa; }
}
