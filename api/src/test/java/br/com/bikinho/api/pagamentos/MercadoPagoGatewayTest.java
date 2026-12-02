package br.com.bikinho.api.pagamentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.bikinho.api.comum.ApiException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** O gateway contra um Mercado Pago de mentira (servidor HTTP local): formato das chamadas e leitura das respostas. */
class MercadoPagoGatewayTest {

    record Chamada(String metodo, String caminho, Map<String, List<String>> cabecalhos, String corpo) {}

    static final String SEGREDO = "segredo-webhook";
    final List<Chamada> chamadas = new CopyOnWriteArrayList<>();
    HttpServer mp;
    ContasRecebimento contas = mock(ContasRecebimento.class);
    PagamentoRepository repo = mock(PagamentoRepository.class);
    MercadoPagoGateway gw;
    UUID prestador = UUID.randomUUID();

    @BeforeEach
    void subir() throws Exception {
        mp = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mp.createContext("/", ex -> {
            String corpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            chamadas.add(new Chamada(ex.getRequestMethod(), ex.getRequestURI().getPath(), ex.getRequestHeaders(), corpo));
            String resp = switch (ex.getRequestMethod() + " " + ex.getRequestURI().getPath()) {
                case "POST /v1/payments" -> """
                        {"id": 123456789, "status": "pending",
                         "point_of_interaction": {"transaction_data": {"qr_code": "00020126PIX", "qr_code_base64": "iVBORw0KG", "ticket_url": "https://mp/ticket"}}}""";
                case "GET /v1/payments/123456789" -> "{\"id\": 123456789, \"status\": \"approved\"}";
                case "POST /oauth/token" -> "{\"access_token\": \"APP_USR-novo\", \"refresh_token\": \"TG-novo\", \"user_id\": 987, \"expires_in\": 15552000}";
                default -> "{}";
            };
            int codigo = 200;
            if (corpo.contains("recusar")) {
                codigo = 400;
                resp = "{\"message\": \"You cannot use application_fee with this payment.\", \"status\": 400}";
            }
            byte[] b = resp.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            ex.sendResponseHeaders(codigo, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        mp.start();
        gw = new MercadoPagoGateway(contas, repo, "http://127.0.0.1:" + mp.getAddress().getPort(), "https://auth.mercadopago.com.br/authorization",
                "123", "cs", "https://api.bikinho/retorno", "https://api.bikinho/webhook", SEGREDO);
        when(contas.buscar(prestador, "mercadopago")).thenReturn(Optional.of(new ContasRecebimento.Conta(prestador, "mercadopago", "987",
                "APP_USR-prestador", "TG-x", Instant.now().plus(100, ChronoUnit.DAYS), Instant.now())));
    }

    @AfterEach
    void descer() {
        mp.stop(0);
    }

    @Test
    void cobraPixComTokenDoPrestadorEComissaoDoBikinho() {
        var p = new Pagamento(UUID.randomUUID(), prestador, "mercadopago", 15750, 2550, 13200);
        var c = gw.cobrar(p, new PagamentoGateway.DadosCobranca("Bikinho: Trocar torneira", "carla@exemplo.com"));

        assertThat(c.idExterno()).isEqualTo("123456789");
        assertThat(c.status()).isEqualTo(Pagamento.Status.PENDENTE);
        assertThat(c.pixCopiaECola()).isEqualTo("00020126PIX");
        assertThat(c.pixQrBase64()).isEqualTo("iVBORw0KG");
        assertThat(c.pixExpiraEm()).isAfter(Instant.now().plus(29, ChronoUnit.MINUTES));

        var ch = chamadas.getFirst();
        assertThat(ch.cabecalhos().get("Authorization")).containsExactly("Bearer APP_USR-prestador");
        assertThat(ch.cabecalhos().get("X-idempotency-key")).containsExactly(p.getId().toString());
        assertThat(ch.corpo()).contains("\"transaction_amount\":157.50", "\"application_fee\":25.50", "\"payment_method_id\":\"pix\"",
                "\"email\":\"carla@exemplo.com\"", "\"external_reference\":\"" + p.getId() + "\"", "\"notification_url\":\"https://api.bikinho/webhook\"");
    }

    @Test
    void recusaDoMercadoPagoViraErroLegivelENao500() {
        var p = new Pagamento(UUID.randomUUID(), prestador, "mercadopago", 15750, 2550, 13200);
        assertThatThrownBy(() -> gw.cobrar(p, new PagamentoGateway.DadosCobranca("recusar", "a@b.com")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(502));
    }

    @Test
    void modoSemComissaoNaoMandaApplicationFee() {
        gw.semComissao = true;
        gw.cobrar(new Pagamento(UUID.randomUUID(), prestador, "mercadopago", 15750, 2550, 13200), new PagamentoGateway.DadosCobranca("x", "a@b.com"));
        assertThat(chamadas.getLast().corpo()).contains("\"transaction_amount\":157.50").doesNotContain("application_fee");
    }

    @Test
    void semEmailDoContratanteNaoCriaPix() {
        var p = new Pagamento(UUID.randomUUID(), prestador, "mercadopago", 15750, 2550, 13200);
        assertThatThrownBy(() -> gw.cobrar(p, new PagamentoGateway.DadosCobranca("x", null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("e-mail");
        assertThat(chamadas).isEmpty();
    }

    @Test
    void webhookSoValeComAssinaturaEConsultaOStatusNoMercadoPago() throws Exception {
        var p = new Pagamento(UUID.randomUUID(), prestador, "mercadopago", 15750, 2550, 13200);
        when(repo.findByProvedorAndIdExterno("mercadopago", "123456789")).thenReturn(Optional.of(p));
        String ts = "1704908010";
        String v1 = hmac("id:123456789;request-id:req-1;ts:" + ts + ";");
        var params = Map.of("data.id", "123456789", "type", "payment");

        assertThatThrownBy(() -> gw.interpretar(Map.of("x-signature", "ts=" + ts + ",v1=" + "00".repeat(32), "x-request-id", "req-1"), params, ""))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> gw.interpretar(Map.of(), params, "")).isInstanceOf(ApiException.class);

        var ev = gw.interpretar(Map.of("X-Signature", "ts=" + ts + ",v1=" + v1, "X-Request-Id", "req-1"), params,
                "{\"type\":\"payment\",\"data\":{\"id\":\"123456789\"}}");
        assertThat(ev).contains(new PagamentoGateway.EventoWebhook("123456789", Pagamento.Status.RETIDO));
        assertThat(chamadas.getLast().cabecalhos().get("Authorization")).containsExactly("Bearer APP_USR-prestador");
    }

    @Test
    void conexaoMandaParaOMercadoPagoETrocaOCodigoPeloToken() {
        assertThat(gw.urlDeConexao("abc")).startsWith("https://auth.mercadopago.com.br/authorization?client_id=123&response_type=code")
                .contains("state=abc", "redirect_uri=https%3A%2F%2Fapi.bikinho%2Fretorno");
        var conta = gw.conectar("TG-codigo");
        assertThat(conta.contaExterna()).isEqualTo("987");
        assertThat(conta.accessToken()).isEqualTo("APP_USR-novo");
        assertThat(chamadas.getLast().corpo()).contains("\"grant_type\":\"authorization_code\"", "\"code\":\"TG-codigo\"", "\"client_secret\":\"cs\"")
                .doesNotContain("test_token");

        gw.tokenTeste = true; // sandbox: prestador usuário de teste precisa de token em modo teste
        gw.conectar("TG-codigo");
        assertThat(chamadas.getLast().corpo()).contains("\"test_token\":true");
    }

    @Test
    void renovaOTokenQuandoEstaPertoDeVencer() {
        when(contas.buscar(prestador, "mercadopago")).thenReturn(Optional.of(new ContasRecebimento.Conta(prestador, "mercadopago", "987",
                "APP_USR-velho", "TG-x", Instant.now().plus(3, ChronoUnit.DAYS), Instant.now())));
        gw.cobrar(new Pagamento(UUID.randomUUID(), prestador, "mercadopago", 15750, 2550, 13200),
                new PagamentoGateway.DadosCobranca("x", "a@b.com"));
        verify(contas).salvar(eq(prestador), eq("mercadopago"), any());
        assertThat(chamadas.getLast().cabecalhos().get("Authorization")).containsExactly("Bearer APP_USR-novo");
    }

    @Test
    void traduzStatusDoMercadoPago() {
        assertThat(MercadoPagoGateway.status("approved")).isEqualTo(Pagamento.Status.RETIDO);
        assertThat(MercadoPagoGateway.status("pending")).isEqualTo(Pagamento.Status.PENDENTE);
        assertThat(MercadoPagoGateway.status("cancelled")).isEqualTo(Pagamento.Status.FALHOU);
        assertThat(MercadoPagoGateway.status("refunded")).isEqualTo(Pagamento.Status.ESTORNADO);
    }

    static String hmac(String manifesto) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SEGREDO.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(manifesto.getBytes(StandardCharsets.UTF_8)));
    }
}
