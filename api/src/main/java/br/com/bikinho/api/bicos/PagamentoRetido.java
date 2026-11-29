package br.com.bikinho.api.bicos;

import java.util.UUID;

/** Publicado pelo módulo de pagamentos quando o gateway confirma que o valor está retido. */
public record PagamentoRetido(UUID bicoId) {}
