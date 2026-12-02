package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.comum.ApiException;
import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Conexão da conta do prestador no provedor de pagamento (OAuth) e a regra "sem conta conectada, não aceita bico". */
@Service
public class RecebimentoService {

    public record Situacao(boolean exigido, boolean conectado, String provedor, Instant conectadoEm) {}

    private final PagamentoGateway gateway;
    private final ContasRecebimento contas;
    private final JdbcClient jdbc;
    private final String retornoApp;
    private final String retornoPortal;
    private final SecureRandom random = new SecureRandom();

    RecebimentoService(Gateways gateways, ContasRecebimento contas, JdbcClient jdbc,
                       @Value("${bikinho.pagamento.retorno-app}") String retornoApp,
                       @Value("${bikinho.pagamento.retorno-portal}") String retornoPortal) {
        this.gateway = gateways.atual();
        this.contas = contas;
        this.jdbc = jdbc;
        this.retornoApp = retornoApp;
        this.retornoPortal = retornoPortal;
    }

    public Situacao situacao(UUID prestador) {
        var c = contas.buscar(prestador, gateway.provedor());
        return new Situacao(gateway.exigeContaDoRecebedor(), c.isPresent(), gateway.provedor(),
                c.map(ContasRecebimento.Conta::conectadoEm).orElse(null));
    }

    /** Chamado pelo aceite: com split, o dinheiro vai direto para a conta do prestador, então ela precisa existir. */
    public void exigirContaPara(UUID prestador) {
        if (gateway.exigeContaDoRecebedor() && contas.buscar(prestador, gateway.provedor()).isEmpty()) {
            throw ApiException.conflito("recebimento_pendente",
                    "Conecte sua conta do Mercado Pago no Perfil para receber e aceitar bicos.");
        }
    }

    @Transactional
    public String iniciarConexao(UUID prestador, String destino) {
        if (!gateway.exigeContaDoRecebedor()) {
            throw ApiException.conflito("conexao_indisponivel", "O provedor de pagamento atual não usa conta conectada.");
        }
        byte[] b = new byte[24];
        random.nextBytes(b);
        String estado = HexFormat.of().formatHex(b);
        jdbc.sql("DELETE FROM oauth_estado WHERE expira_em < now()").update();
        jdbc.sql("INSERT INTO oauth_estado (estado, usuario_id, destino, expira_em) VALUES (:e, :u, :d, :x)")
                .param("e", estado).param("u", prestador).param("d", "portal".equals(destino) ? "portal" : "app")
                .param("x", Timestamp.from(Instant.now().plus(Duration.ofMinutes(15)))).update();
        return gateway.urlDeConexao(estado);
    }

    /** Retorno do OAuth. Devolve para onde mandar o navegador (app ou portal), com ?recebimento=ok|erro. */
    @Transactional
    public String concluirConexao(String estado, String codigo) {
        record Pedido(UUID usuario, String destino) {}
        Optional<Pedido> p = jdbc.sql("DELETE FROM oauth_estado WHERE estado = :e AND expira_em > now() RETURNING usuario_id, destino")
                .param("e", estado == null ? "" : estado)
                .query((rs, i) -> new Pedido(rs.getObject(1, UUID.class), rs.getString(2))).optional();
        if (p.isEmpty()) {
            return retornoPortal + "?recebimento=expirado";
        }
        String base = "portal".equals(p.get().destino()) ? retornoPortal : retornoApp;
        if (codigo == null || codigo.isBlank()) {
            return base + "?recebimento=cancelado";
        }
        try {
            contas.salvar(p.get().usuario(), gateway.provedor(), gateway.conectar(codigo));
            return base + "?recebimento=ok";
        } catch (RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger(RecebimentoService.class).warn("Falha ao conectar conta de recebimento: {}", e.getMessage());
            return base + "?recebimento=erro";
        }
    }

    @Transactional
    public void desconectar(UUID prestador) {
        contas.remover(prestador);
    }
}
