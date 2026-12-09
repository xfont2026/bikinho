package br.com.bikinho.api.pagamentos;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

/**
 * Contrato com o provedor de pagamento. Implementações: "fake" (desenvolvimento) e "mercadopago" (split com a conta
 * do prestador conectada por OAuth). Cada provedor novo vira uma implementação desta interface.
 */
public interface PagamentoGateway {

    String provedor();

    /** Cria a cobrança do contratante. Pode já voltar RETIDO (aprovação síncrona) ou PENDENTE (aguardar webhook). */
    Cobranca cobrar(Pagamento p, DadosCobranca dados);

    /** Libera o valor retido para o prestador. No split do Mercado Pago o dinheiro já está com ele: não há o que fazer. */
    void liberar(Pagamento p);

    /** Cancela uma cobrança pendente ou estorna uma paga. */
    void cancelar(Pagamento p);

    /** Valida a assinatura e traduz o webhook. Vazio = ignorar. */
    Optional<EventoWebhook> interpretar(Map<String, String> cabecalhos, Map<String, String> parametros, String corpo);

    /**
     * Por quanto tempo, no máximo, o provedor segura o dinheiro antes de liberá-lo sozinho. Nulo = até a API mandar.
     * Bicos com data além desse horizonte não podem ser pagos (o dinheiro sairia antes da confirmação).
     */
    default java.time.Duration retencaoMaxima() { return null; }

    /** Se o prestador precisa conectar a própria conta no provedor antes de aceitar bicos. */
    default boolean exigeContaDoRecebedor() { return false; }

    /** Endereço de autorização (OAuth) do provedor; "estado" volta no retorno. */
    default String urlDeConexao(String estado) {
        throw new UnsupportedOperationException("O provedor " + provedor() + " não usa conta conectada.");
    }

    /** Troca o código do retorno do OAuth pelas credenciais da conta do prestador. */
    default ContaConectada conectar(String codigo) {
        throw new UnsupportedOperationException("O provedor " + provedor() + " não usa conta conectada.");
    }

    record DadosCobranca(String descricao, String emailPagador) {}

    /** modalidade: como o dinheiro ficou no provedor ("split", "retencao"); nulo quando não se aplica. */
    record Cobranca(String idExterno, Pagamento.Status status, String checkoutUrl, String pixCopiaECola,
                    String pixQrBase64, Instant pixExpiraEm, String modalidade) {}

    record EventoWebhook(String idExterno, Pagamento.Status status) {}

    record ContaConectada(String contaExterna, String accessToken, String refreshToken, Instant expiraEm) {}
}
