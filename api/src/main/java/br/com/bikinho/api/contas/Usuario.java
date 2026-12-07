package br.com.bikinho.api.contas;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "usuario")
public class Usuario {

    public enum Status { ATIVO, BLOQUEADO, EXCLUIDO }

    @Id
    private UUID id;
    @Enumerated(EnumType.STRING)
    private TipoUsuario tipo;
    private String nome;
    private String telefone;
    private String email;
    @Enumerated(EnumType.STRING)
    private Status status = Status.ATIVO;
    private Instant consentimentoEm;
    private String termosVersao;
    private Instant excluidoEm;
    private Instant criadoEm;

    protected Usuario() {}

    public Usuario(String telefone) {
        this.id = UUID.randomUUID();
        this.telefone = telefone;
        this.criadoEm = Instant.now();
    }

    public void completarCadastro(TipoUsuario tipo, String nome, String email) {
        this.tipo = tipo;
        this.nome = nome;
        this.email = email;
        this.consentimentoEm = Instant.now();
    }

    public void aceitarTermos(String versao) {
        this.termosVersao = versao;
        this.consentimentoEm = Instant.now();
    }

    /**
     * Exclusão a pedido (LGPD): some tudo que identifica a pessoa. O id fica, porque bicos, pagamentos e avaliações
     * precisam ser guardados por obrigação legal e fiscal; o telefone vira um valor que nunca mais entra (o mesmo
     * número pode criar uma conta nova do zero).
     */
    public void anonimizar() {
        this.nome = "Conta excluída";
        this.email = null;
        this.telefone = "x" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        this.status = Status.EXCLUIDO;
        this.excluidoEm = Instant.now();
    }

    public void atualizarDados(String nome, String email) {
        this.nome = nome;
        this.email = email;
    }

    public void tornarAdmin() { this.tipo = TipoUsuario.ADMIN; }

    public void setStatus(Status status) { this.status = status; }

    public boolean cadastroCompleto() { return tipo != null; }

    public boolean ativo() { return status == Status.ATIVO; }

    public UUID getId() { return id; }
    public TipoUsuario getTipo() { return tipo; }
    public String getNome() { return nome; }
    public String getTelefone() { return telefone; }
    public String getEmail() { return email; }
    public Status getStatus() { return status; }
    public Instant getCriadoEm() { return criadoEm; }
    public Instant getConsentimentoEm() { return consentimentoEm; }
    public String getTermosVersao() { return termosVersao; }
}
