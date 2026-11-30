package br.com.bikinho.api.notificacoes;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispositivoService {

    private final JdbcClient jdbc;

    DispositivoService(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** O token passa a ser do usuário atual, mesmo que antes fosse de outra conta no mesmo aparelho. */
    @Transactional
    public void registrar(UUID usuario, String token, String plataforma) {
        jdbc.sql("""
                INSERT INTO dispositivo_push (token, usuario_id, plataforma) VALUES (:t, :u, :p)
                ON CONFLICT (token) DO UPDATE SET usuario_id = :u, plataforma = :p, atualizado_em = now()
                """).param("t", token).param("u", usuario).param("p", plataforma).update();
    }

    @Transactional
    public void remover(UUID usuario, String token) {
        jdbc.sql("DELETE FROM dispositivo_push WHERE token = :t AND usuario_id = :u").param("t", token).param("u", usuario).update();
    }

    @Transactional
    public void descartar(Collection<String> tokens) {
        if (tokens.isEmpty()) return;
        jdbc.sql("DELETE FROM dispositivo_push WHERE token IN (:t)").param("t", tokens).update();
    }

    public List<String> tokens(Collection<UUID> usuarios) {
        if (usuarios.isEmpty()) return List.of();
        return jdbc.sql("SELECT token FROM dispositivo_push WHERE usuario_id IN (:u)").param("u", usuarios).query(String.class).list();
    }
}
