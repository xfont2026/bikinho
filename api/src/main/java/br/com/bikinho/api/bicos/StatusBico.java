package br.com.bikinho.api.bicos;

/**
 * ABERTO → (prestador aceita) AGUARDANDO_PAGAMENTO → (pagamento retido) ACEITO → (prestador conclui) CONCLUIDO
 * → (fornecedor confirma ou prazo vence) PAGO. CONCLUIDO, ou ACEITO depois da data, pode virar EM_CONTESTACAO;
 * o suporte decide entre PAGO (libera) e CANCELADO (estorna). ACEITO volta a ABERTO se o prestador desistir (estorno)
 * e vira CANCELADO se o fornecedor cancelar até 24 h antes da data (estorno).
 */
public enum StatusBico { ABERTO, AGUARDANDO_PAGAMENTO, ACEITO, CONCLUIDO, EM_CONTESTACAO, PAGO, CANCELADO }
