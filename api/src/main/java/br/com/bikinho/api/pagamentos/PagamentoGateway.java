package br.com.bikinho.api.pagamentos;

import java.util.Map;
import java.util.Optional;

/**
 * Contrato com o gateway de marketplace (split + custódia). O provedor ainda será escolhido entre
 * Mercado Pago, Pagar.me, Asaas e Iugu; cada um vira uma implementação desta interface.
 */
public interface PagamentoGateway {

    String provedor();

    /** Cria a cobrança do contratante. Pode já voltar RETIDO (aprovação síncrona) ou PENDENTE (aguardar webhook). */
    Cobranca cobrar(Pagamento p, String descricao);

    /** Libera o valor retido: repasse ao prestador e comissão para a plataforma. */
    void liberar(Pagamento p);

    /** Cancela uma cobrança pendente ou estorna uma retida. */
    void cancelar(Pagamento p);

    /** Valida a assinatura e traduz o webhook. Vazio = ignorar. */
    Optional<EventoWebhook> interpretar(Map<String, String> cabecalhos, String corpo);

    record Cobranca(String idExterno, Pagamento.Status status, String checkoutUrl, String pixCopiaECola) {}

    record EventoWebhook(String idExterno, Pagamento.Status status) {}
}
