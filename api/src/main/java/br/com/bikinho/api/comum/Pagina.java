package br.com.bikinho.api.comum;

import java.util.List;

public record Pagina<T>(List<T> itens, String proximoCursor) {}
