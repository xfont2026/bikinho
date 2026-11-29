package br.com.bikinho.api.bicos;

/**
 * ABERTO → (prestador aceita) AGUARDANDO_PAGAMENTO → (pagamento retido) ACEITO → (prestador conclui) CONCLUIDO
 * → (fornecedor confirma ou prazo vence) PAGO. CANCELADO só a partir de ABERTO ou AGUARDANDO_PAGAMENTO.
 */
public enum StatusBico { ABERTO, AGUARDANDO_PAGAMENTO, ACEITO, CONCLUIDO, PAGO, CANCELADO }
