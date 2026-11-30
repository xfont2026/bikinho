package br.com.bikinho.api.notificacoes;

import java.util.Map;

/** Uma notificação para o celular. "dados" vai junto para o app saber qual tela abrir. */
public record Push(String titulo, String corpo, Map<String, String> dados) {}
