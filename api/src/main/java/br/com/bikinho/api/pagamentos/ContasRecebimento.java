package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.comum.Cifra;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Guarda a conta conectada de cada prestador. Os tokens nunca saem daqui em claro, a não ser para o gateway. */
@Component
class ContasRecebimento {

    record Conta(UUID usuarioId, String provedor, String contaExterna, String accessToken, String refreshToken,
                 Instant expiraEm, Instant conectadoEm) {}

    private final JdbcClient jdbc;
    private final Cifra cifra;

    ContasRecebimento(JdbcClient jdbc, Cifra cifra) {
        this.jdbc = jdbc;
        this.cifra = cifra;
    }

    void salvar(UUID usuario, String provedor, PagamentoGateway.ContaConectada c) {
        jdbc.sql("""
                INSERT INTO conta_recebimento (usuario_id, provedor, conta_externa, access_token_cifrado, refresh_token_cifrado, expira_em)
                VALUES (:u, :p, :c, :a, :r, :e)
                ON CONFLICT (usuario_id) DO UPDATE SET provedor = :p, conta_externa = :c, access_token_cifrado = :a,
                    refresh_token_cifrado = :r, expira_em = :e, atualizado_em = now()
                """)
                .param("u", usuario).param("p", provedor).param("c", c.contaExterna())
                .param("a", cifra.cifrar(c.accessToken())).param("r", cifra.cifrar(c.refreshToken()))
                .param("e", c.expiraEm() == null ? null : Timestamp.from(c.expiraEm()))
                .update();
    }

    Optional<Conta> buscar(UUID usuario, String provedor) {
        return jdbc.sql("""
                SELECT usuario_id, provedor, conta_externa, access_token_cifrado, refresh_token_cifrado, expira_em, conectado_em
                FROM conta_recebimento WHERE usuario_id = :u AND provedor = :p
                """).param("u", usuario).param("p", provedor)
                .query((rs, i) -> new Conta(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                        cifra.decifrar(rs.getString(4)), cifra.decifrar(rs.getString(5)),
                        rs.getTimestamp(6) == null ? null : rs.getTimestamp(6).toInstant(), rs.getTimestamp(7).toInstant()))
                .optional();
    }

    void remover(UUID usuario) {
        jdbc.sql("DELETE FROM conta_recebimento WHERE usuario_id = :u").param("u", usuario).update();
    }
}
