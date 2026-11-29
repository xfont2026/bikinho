package br.com.bikinho.api.bicos;

import java.util.UUID;

/** Publicado a cada transição; alimenta pagamentos, notificações e auditoria. autorId nulo = sistema. */
public record BicoStatusAlterado(UUID bicoId, StatusBico de, StatusBico para, UUID autorId) {}
