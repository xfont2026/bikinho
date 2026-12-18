package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.comum.ApiException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Mercado Pago de marketplace: cada prestador conecta a conta dele por OAuth. Dois modos (bikinho.pagamento.mercadopago.modo):
 * <ul>
 *   <li><b>split</b> (padrão): o Pix é criado com o token do prestador e a comissão vai em "application_fee". O dinheiro cai
 *       na conta do prestador quando o Pix é pago; liberar não faz nada e o estorno sai do saldo dele.</li>
 *   <li><b>retencao</b>: Advanced Payments (precisa ser habilitado pelo Mercado Pago na conta do Bikinho). O Pix é criado com o
 *       token do Bikinho e um repasse ("disbursement") para o prestador com data de liberação distante; o Bikinho libera
 *       (/disburses) quando o contratante confirma, e o estorno não depende do saldo do prestador.</li>
 * </ul>
 * Cada pagamento guarda a modalidade com que foi criado: trocar de modo não afeta liberar/estornar os antigos.
 */
@Component
@ConditionalOnProperty(name = "bikinho.pagamento.provedor", havingValue = "mercadopago")
class MercadoPagoGateway implements PagamentoGateway {

    private static final Logger log = LoggerFactory.getLogger(MercadoPagoGateway.class);
    static final String PROVEDOR = "mercadopago";
    static final String SPLIT = "split";
    static final String RETENCAO = "retencao";
    private static final Duration VALIDADE_PIX = Duration.ofMinutes(30);
    private static final Duration RENOVAR_ANTES = Duration.ofDays(15);
    private static final DateTimeFormatter DATA_MP = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private static final ZoneOffset BRASILIA = ZoneOffset.ofHours(-3);

    private final RestClient http;
    private final JsonMapper json = JsonMapper.builder().build();
    private final ContasRecebimento contas;
    private final PagamentoRepository pagamentos;
    private final String clientId;
    private final String clientSecret;
    private final String urlAutorizacao;
    private final String redirectUri;
    private final String urlNotificacao;
    private final String segredoWebhook;

    /** Sandbox: pede ao MP token em modo teste (test_token), único que aceita prestador "usuário de teste". */
    @Value("${bikinho.pagamento.mercadopago.token-teste:false}")
    boolean tokenTeste;

    /**
     * Só para testar com a própria conta da aplicação como prestador: o MP recusa comissão quando quem recebe é o dono
     * do marketplace, então o Pix sai sem application_fee. Nunca ligue em produção (o Bikinho deixaria de ganhar).
     */
    @Value("${bikinho.pagamento.mercadopago.sem-comissao:false}")
    boolean semComissao;

    /** "split" ou "retencao" (Advanced Payments). */
    @Value("${bikinho.pagamento.mercadopago.modo:split}")
    String modo = SPLIT;

    /** Access token da própria aplicação do Bikinho: no modo retenção o pagamento é criado e liberado com ele. */
    @Value("${bikinho.pagamento.mercadopago.access-token:}")
    String tokenDaPlataforma = "";

    /** Retenção: dias até o Mercado Pago liberar sozinho se o Bikinho não liberar antes. */
    @Value("${bikinho.pagamento.mercadopago.dias-retencao:60}")
    int diasRetencao = 60;

    @jakarta.annotation.PostConstruct
    void avisar() {
        if (semComissao) log.warn("[DEV] Mercado Pago cobrando SEM comissão (bikinho.pagamento.mercadopago.sem-comissao). Nunca ligue em produção.");
        if (!SPLIT.equals(modo) && !RETENCAO.equals(modo)) {
            throw new IllegalStateException("bikinho.pagamento.mercadopago.modo deve ser split ou retencao, não " + modo);
        }
        if (RETENCAO.equals(modo) && tokenDaPlataforma.isBlank()) {
            throw new IllegalStateException("Modo retenção sem BIKINHO_MP_ACCESS_TOKEN (access token da aplicação do Bikinho).");
        }
        log.info("Mercado Pago no modo {}{}", modo, RETENCAO.equals(modo) ? " (liberação automática em " + diasRetencao + " dias)" : "");
    }

    @Override
    public Duration retencaoMaxima() {
        return RETENCAO.equals(modo) ? Duration.ofDays(diasRetencao) : null;
    }

    MercadoPagoGateway(ContasRecebimento contas, PagamentoRepository pagamentos,
                       @Value("${bikinho.pagamento.mercadopago.api-url:https://api.mercadopago.com}") String apiUrl,
                       @Value("${bikinho.pagamento.mercadopago.auth-url:https://auth.mercadopago.com.br/authorization}") String urlAutorizacao,
                       @Value("${bikinho.pagamento.mercadopago.client-id}") String clientId,
                       @Value("${bikinho.pagamento.mercadopago.client-secret}") String clientSecret,
                       @Value("${bikinho.pagamento.mercadopago.redirect-uri}") String redirectUri,
                       @Value("${bikinho.pagamento.mercadopago.notification-url}") String urlNotificacao,
                       @Value("${bikinho.pagamento.mercadopago.webhook-secret}") String segredoWebhook) {
        if (clientId.isBlank() || clientSecret.isBlank() || segredoWebhook.isBlank()) {
            throw new IllegalStateException("Mercado Pago sem credenciais: defina BIKINHO_MP_CLIENT_ID, BIKINHO_MP_CLIENT_SECRET e BIKINHO_MP_WEBHOOK_SECRET.");
        }
        this.http = RestClient.builder().baseUrl(apiUrl).build();
        this.contas = contas;
        this.pagamentos = pagamentos;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.urlAutorizacao = urlAutorizacao;
        this.redirectUri = redirectUri;
        this.urlNotificacao = urlNotificacao;
        this.segredoWebhook = segredoWebhook;
    }

    @Override
    public String provedor() { return PROVEDOR; }

    @Override
    public boolean exigeContaDoRecebedor() { return true; }

    // ----- OAuth: conta do prestador -----

    @Override
    public String urlDeConexao(String estado) {
        return urlAutorizacao + "?client_id=" + enc(clientId) + "&response_type=code&platform_id=mp"
                + "&state=" + enc(estado) + "&redirect_uri=" + enc(redirectUri);
    }

    @Override
    public ContaConectada conectar(String codigo) {
        return trocarToken(Map.of("grant_type", "authorization_code", "code", codigo, "redirect_uri", redirectUri));
    }

    private ContaConectada trocarToken(Map<String, String> extra) {
        var corpo = new LinkedHashMap<String, Object>(extra);
        corpo.put("client_id", clientId);
        corpo.put("client_secret", clientSecret);
        if (tokenTeste) corpo.put("test_token", true);
        JsonNode r = http.post().uri("/oauth/token").contentType(MediaType.APPLICATION_JSON).body(corpo)
                .retrieve().body(JsonNode.class);
        if (r == null || !r.hasNonNull("access_token")) {
            throw new IllegalStateException("Mercado Pago não devolveu o access_token.");
        }
        long expiraSeg = r.path("expires_in").asLong(0);
        return new ContaConectada(r.path("user_id").asString(), r.path("access_token").asString(),
                r.path("refresh_token").isMissingNode() ? null : r.path("refresh_token").asString(),
                expiraSeg > 0 ? Instant.now().plusSeconds(expiraSeg) : null);
    }

    /** Token da conta do prestador, renovado quando faltam menos de 15 dias para vencer. */
    private String tokenDo(UUID recebedor) {
        var conta = contas.buscar(recebedor, PROVEDOR).orElseThrow(() -> ApiException.conflito("recebimento_pendente",
                "O prestador deste bico ainda não conectou a conta do Mercado Pago."));
        if (conta.expiraEm() != null && conta.refreshToken() != null && conta.expiraEm().isBefore(Instant.now().plus(RENOVAR_ANTES))) {
            try {
                var nova = trocarToken(Map.of("grant_type", "refresh_token", "refresh_token", conta.refreshToken()));
                contas.salvar(recebedor, PROVEDOR, nova);
                return nova.accessToken();
            } catch (RuntimeException e) {
                log.warn("Não foi possível renovar o token do Mercado Pago do prestador {}: {}", recebedor, e.getMessage());
            }
        }
        return conta.accessToken();
    }

    // ----- cobrança -----

    @Override
    public Cobranca cobrar(Pagamento p, DadosCobranca dados) {
        if (dados.emailPagador() == null || dados.emailPagador().isBlank()) {
            throw ApiException.invalido("email_obrigatorio", "Cadastre seu e-mail em Conta para pagar com Pix.");
        }
        return RETENCAO.equals(modo) ? cobrarRetido(p, dados) : cobrarSplit(p, dados);
    }

    private Cobranca cobrarSplit(Pagamento p, DadosCobranca dados) {
        Instant expira = Instant.now().plus(VALIDADE_PIX);
        var corpo = new LinkedHashMap<String, Object>();
        corpo.put("transaction_amount", reais(p.getValorTotalCentavos()));
        corpo.put("description", dados.descricao());
        corpo.put("payment_method_id", "pix");
        corpo.put("payer", Map.of("email", dados.emailPagador()));
        if (!semComissao) corpo.put("application_fee", reais(p.getComissaoCentavos()));
        corpo.put("external_reference", p.getId().toString());
        corpo.put("notification_url", urlNotificacao);
        corpo.put("date_of_expiration", DATA_MP.format(OffsetDateTime.ofInstant(expira, BRASILIA)));

        JsonNode r;
        try {
            r = http.post().uri("/v1/payments")
                    .header("Authorization", "Bearer " + tokenDo(p.getRecebedorId()))
                    .header("X-Idempotency-Key", p.getId().toString())
                    .contentType(MediaType.APPLICATION_JSON).body(corpo)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw recusa(p, e);
        }
        if (r == null || !r.hasNonNull("id")) {
            throw new IllegalStateException("Mercado Pago não devolveu o pagamento criado.");
        }
        JsonNode pix = r.path("point_of_interaction").path("transaction_data");
        return new Cobranca(r.path("id").asString(), status(r.path("status").asString()),
                texto(pix, "ticket_url"), texto(pix, "qr_code"), texto(pix, "qr_code_base64"), expira, SPLIT);
    }

    /**
     * Advanced Payments: um pagamento Pix do contratante e um repasse para o prestador (collector_id = conta conectada),
     * com a comissão do Bikinho em application_fee e liberação só em "dias-retencao" dias, salvo se o Bikinho liberar antes.
     */
    private Cobranca cobrarRetido(Pagamento p, DadosCobranca dados) {
        var conta = contas.buscar(p.getRecebedorId(), PROVEDOR).orElseThrow(() -> ApiException.conflito("recebimento_pendente",
                "O prestador deste bico ainda não conectou a conta do Mercado Pago."));
        Instant expira = Instant.now().plus(VALIDADE_PIX);
        String ref = p.getId().toString();
        var pagamento = new LinkedHashMap<String, Object>();
        pagamento.put("payment_method_id", "pix");
        pagamento.put("payment_type_id", "bank_transfer");
        pagamento.put("transaction_amount", reais(p.getValorTotalCentavos()));
        pagamento.put("description", dados.descricao());
        pagamento.put("external_reference", ref);
        pagamento.put("date_of_expiration", DATA_MP.format(OffsetDateTime.ofInstant(expira, BRASILIA)));
        var repasse = new LinkedHashMap<String, Object>();
        repasse.put("amount", reais(p.getValorTotalCentavos()));
        repasse.put("external_reference", ref);
        repasse.put("collector_id", Long.parseLong(conta.contaExterna()));
        if (!semComissao) repasse.put("application_fee", reais(p.getComissaoCentavos()));
        repasse.put("money_release_days", diasRetencao);
        var corpo = new LinkedHashMap<String, Object>();
        corpo.put("payments", java.util.List.of(pagamento));
        corpo.put("disbursements", java.util.List.of(repasse));
        corpo.put("payer", Map.of("email", dados.emailPagador()));
        corpo.put("external_reference", ref);
        corpo.put("description", dados.descricao());
        corpo.put("binary_mode", false);
        corpo.put("notification_url", urlNotificacao);

        JsonNode r;
        try {
            r = http.post().uri("/v1/advanced_payments")
                    .header("Authorization", "Bearer " + tokenDaPlataforma)
                    .header("X-Idempotency-Key", ref)
                    .contentType(MediaType.APPLICATION_JSON).body(corpo)
                    .retrieve().body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw recusa(p, e);
        }
        if (r == null || !r.hasNonNull("id")) {
            throw new IllegalStateException("Mercado Pago não devolveu o pagamento avançado criado.");
        }
        JsonNode interno = r.path("payments").path(0);
        JsonNode pix = interno.path("point_of_interaction").path("transaction_data");
        if (!pix.hasNonNull("qr_code") && interno.hasNonNull("id")) {
            // a resposta do pagamento avançado pode não trazer o QR: ele vem do pagamento Pix interno
            JsonNode completo = http.get().uri("/v1/payments/{id}", interno.get("id").asString())
                    .header("Authorization", "Bearer " + tokenDaPlataforma).retrieve().body(JsonNode.class);
            if (completo != null) pix = completo.path("point_of_interaction").path("transaction_data");
        }
        return new Cobranca(r.path("id").asString(), status(r.path("status").asString()),
                texto(pix, "ticket_url"), texto(pix, "qr_code"), texto(pix, "qr_code_base64"), expira, RETENCAO);
    }

    /** Recusa ou falha do MP (4xx e 5xx; ele devolve 500 até para dado inválido): registra o motivo e devolve algo legível. */
    private static ApiException recusa(Pagamento p, RestClientResponseException e) {
        log.warn("Mercado Pago recusou a cobrança do pagamento {}: {} {}", p.getId(), e.getStatusCode(), e.getResponseBodyAsString());
        return new ApiException(HttpStatus.BAD_GATEWAY, "pagamento_recusado",
                "O Mercado Pago recusou gerar o Pix agora. Tente de novo em instantes ou fale com o suporte.");
    }

    private static boolean retido(Pagamento p) {
        return RETENCAO.equals(p.getModalidade());
    }

    @Override
    public void liberar(Pagamento p) {
        if (!retido(p)) {
            // split: o valor do prestador já caiu na conta dele quando o Pix foi pago
            log.info("Mercado Pago: pagamento {} confirmado pelo contratante (repasse já feito pelo split).", p.getIdExterno());
            return;
        }
        // libera agora o repasse que estava programado para daqui a "dias-retencao" dias
        try {
            http.post().uri("/v1/advanced_payments/{id}/disburses", p.getIdExterno())
                    .header("Authorization", "Bearer " + tokenDaPlataforma)
                    .header("X-Idempotency-Key", "liberar-" + p.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("money_release_date", DATA_MP.format(OffsetDateTime.now(BRASILIA))))
                    .retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            log.warn("Mercado Pago recusou liberar o pagamento {}: {} {}", p.getId(), e.getStatusCode(), e.getResponseBodyAsString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "liberacao_recusada",
                    "O Mercado Pago não liberou o pagamento agora. Tente de novo em instantes; nada foi alterado.");
        }
    }

    @Override
    public void cancelar(Pagamento p) {
        if (p.getIdExterno() == null) return;
        if (retido(p)) {
            cancelarRetido(p);
            return;
        }
        String token = tokenDo(p.getRecebedorId());
        if (p.getStatus() == Pagamento.Status.PENDENTE) {
            try {
                http.put().uri("/v1/payments/{id}", p.getIdExterno()).header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).body(Map.of("status", "cancelled")).retrieve().toBodilessEntity();
            } catch (RuntimeException e) {
                // o Pix vence sozinho em 30 min; se for pago mesmo assim, o webhook estorna
                log.warn("Não foi possível cancelar o Pix {} no Mercado Pago: {}", p.getIdExterno(), e.getMessage());
            }
        } else if (p.getStatus() == Pagamento.Status.RETIDO) {
            // o estorno sai do saldo do prestador no Mercado Pago; sem saldo, o MP recusa e o caso vai para o suporte
            try {
                http.post().uri("/v1/payments/{id}/refunds", p.getIdExterno()).header("Authorization", "Bearer " + token)
                        .header("X-Idempotency-Key", "estorno-" + p.getId())
                        .contentType(MediaType.APPLICATION_JSON).body(Map.of()).retrieve().toBodilessEntity();
            } catch (RestClientResponseException e) {
                log.warn("Mercado Pago recusou o estorno do pagamento {}: {} {}", p.getId(), e.getStatusCode(), e.getResponseBodyAsString());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "estorno_recusado",
                        "O Mercado Pago recusou o estorno (saldo do prestador?). Nada foi cancelado; resolva pelo painel do Mercado Pago.");
            }
        }
    }

    private void cancelarRetido(Pagamento p) {
        if (p.getStatus() == Pagamento.Status.PENDENTE) {
            try {
                http.put().uri("/v1/advanced_payments/{id}", p.getIdExterno()).header("Authorization", "Bearer " + tokenDaPlataforma)
                        .contentType(MediaType.APPLICATION_JSON).body(Map.of("status", "cancelled")).retrieve().toBodilessEntity();
            } catch (RuntimeException e) {
                log.warn("Não foi possível cancelar o Pix {} no Mercado Pago: {}", p.getIdExterno(), e.getMessage());
            }
        } else if (p.getStatus() == Pagamento.Status.RETIDO) {
            // o dinheiro ainda está retido no Mercado Pago: o estorno não depende do saldo do prestador
            try {
                http.post().uri("/v1/advanced_payments/{id}/refunds", p.getIdExterno()).header("Authorization", "Bearer " + tokenDaPlataforma)
                        .header("X-Idempotency-Key", "estorno-" + p.getId())
                        .contentType(MediaType.APPLICATION_JSON).body(Map.of()).retrieve().toBodilessEntity();
            } catch (RestClientResponseException e) {
                log.warn("Mercado Pago recusou o estorno do pagamento {}: {} {}", p.getId(), e.getStatusCode(), e.getResponseBodyAsString());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "estorno_recusado",
                        "O Mercado Pago recusou o estorno. Nada foi cancelado; tente de novo ou resolva pelo painel do Mercado Pago.");
            }
        }
    }

    // ----- webhook -----

    @Override
    public Optional<EventoWebhook> interpretar(Map<String, String> cabecalhos, Map<String, String> parametros, String corpo) {
        JsonNode body = corpo == null || corpo.isBlank() ? json.createObjectNode() : json.readTree(corpo);
        String tipo = Optional.ofNullable(parametros.get("type")).orElse(body.path("type").asString(""));
        String idPagamento = Optional.ofNullable(parametros.get("data.id")).orElse(body.path("data").path("id").asString(""));
        if (!assinaturaValida(cabecalho(cabecalhos, "x-signature"), cabecalho(cabecalhos, "x-request-id"), idPagamento)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "assinatura_invalida", "Assinatura do webhook inválida.");
        }
        if (idPagamento.isBlank()) {
            return Optional.empty();
        }
        // o MP só manda o id: o estado verdadeiro sempre vem de uma consulta
        if (tipo.contains("advanced")) {
            // aviso do próprio pagamento avançado (modo retenção)
            return pagamentos.findByProvedorAndIdExterno(PROVEDOR, idPagamento).filter(MercadoPagoGateway::retido)
                    .map(p -> new EventoWebhook(p.getIdExterno(), consultarRetido(p)));
        }
        if (!"payment".equals(tipo)) {
            return Optional.empty();
        }
        // split: o id é o do pagamento, consultado com o token do prestador dono dele
        var split = pagamentos.findByProvedorAndIdExterno(PROVEDOR, idPagamento);
        if (split.isPresent()) {
            Pagamento p = split.get();
            JsonNode r = http.get().uri("/v1/payments/{id}", idPagamento)
                    .header("Authorization", "Bearer " + tokenDo(p.getRecebedorId())).retrieve().body(JsonNode.class);
            return Optional.of(new EventoWebhook(idPagamento, status(r == null ? "" : r.path("status").asString())));
        }
        // retenção: o aviso vem do Pix interno; o external_reference dele é o id do nosso pagamento
        if (tokenDaPlataforma.isBlank()) {
            return Optional.empty();
        }
        JsonNode interno;
        try {
            interno = http.get().uri("/v1/payments/{id}", idPagamento)
                    .header("Authorization", "Bearer " + tokenDaPlataforma).retrieve().body(JsonNode.class);
        } catch (RestClientResponseException e) {
            log.info("Webhook do Mercado Pago para pagamento {} que não é do Bikinho: {}", idPagamento, e.getStatusCode());
            return Optional.empty();
        }
        String ref = interno == null ? "" : interno.path("external_reference").asString("");
        return uuid(ref).flatMap(pagamentos::findById).filter(MercadoPagoGateway::retido)
                .map(p -> new EventoWebhook(p.getIdExterno(), consultarRetido(p)));
    }

    private Pagamento.Status consultarRetido(Pagamento p) {
        JsonNode r = http.get().uri("/v1/advanced_payments/{id}", p.getIdExterno())
                .header("Authorization", "Bearer " + tokenDaPlataforma).retrieve().body(JsonNode.class);
        return status(r == null ? "" : r.path("status").asString());
    }

    private static Optional<UUID> uuid(String s) {
        try {
            return Optional.of(UUID.fromString(s));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** x-signature = "ts=...,v1=..."; v1 = HMAC-SHA256(segredo, "id:{data.id};request-id:{x-request-id};ts:{ts};"). */
    boolean assinaturaValida(String assinatura, String requestId, String idPagamento) {
        if (assinatura == null) return false;
        String ts = null, v1 = null;
        for (String parte : assinatura.split(",")) {
            String[] kv = parte.trim().split("=", 2);
            if (kv.length != 2) continue;
            if (kv[0].equals("ts")) ts = kv[1];
            if (kv[0].equals("v1")) v1 = kv[1];
        }
        if (ts == null || v1 == null) return false;
        StringBuilder manifesto = new StringBuilder();
        if (!idPagamento.isBlank()) manifesto.append("id:").append(idPagamento.matches("[A-Za-z0-9]+") ? idPagamento.toLowerCase() : idPagamento).append(';');
        if (requestId != null && !requestId.isBlank()) manifesto.append("request-id:").append(requestId).append(';');
        manifesto.append("ts:").append(ts).append(';');
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredoWebhook.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] esperado = mac.doFinal(manifesto.toString().getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(esperado, HexFormat.of().parseHex(v1.toLowerCase()));
        } catch (Exception e) {
            return false;
        }
    }

    static Pagamento.Status status(String mp) {
        return switch (mp) {
            case "approved", "authorized" -> Pagamento.Status.RETIDO;
            case "refunded", "charged_back" -> Pagamento.Status.ESTORNADO;
            case "rejected", "cancelled" -> Pagamento.Status.FALHOU;
            default -> Pagamento.Status.PENDENTE; // pending, in_process, in_mediation
        };
    }

    private static BigDecimal reais(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }

    private static String texto(JsonNode n, String campo) {
        return n.hasNonNull(campo) ? n.get(campo).asString() : null;
    }

    private static String cabecalho(Map<String, String> cabecalhos, String nome) {
        return cabecalhos.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(nome)).map(Map.Entry::getValue).findFirst().orElse(null);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
