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
}
