package br.com.bikinho.api.bicos;

import br.com.bikinho.api.comum.Dinheiro;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Visão do bico para quem está pedindo: endereço e telefone só aparecem quando "revelaContato". */
public record BicoDto(
        UUID id, String titulo, String descricao,
        CategoriaResumo categoria, BigDecimal quantidade, int ajustePct,
        long valorCentavos, BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct, Dinheiro.Split split,
        StatusBico status, LocalDate data, String bairro, String cidade, String endereco, Double distanciaKm,
        Pessoa fornecedor, Pessoa prestador, Integer nota, List<String> acoes, Instant criadoEm) {

    public record CategoriaResumo(String id, String nome, String unidade) {}

    public record Pessoa(UUID id, String nome, String telefone) {}
}
