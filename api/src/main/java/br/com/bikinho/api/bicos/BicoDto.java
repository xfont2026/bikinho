package br.com.bikinho.api.bicos;

import br.com.bikinho.api.comum.Dinheiro;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Visão do bico para quem está pedindo: endereço e telefone só aparecem quando "revelaContato".
 * prazoCancelamento: até quando o fornecedor cancela um bico pago com estorno (só em ACEITO).
 * prazoContestacao: até quando o fornecedor confirma ou contesta (só em CONCLUIDO); depois, confirmação automática.
 */
public record BicoDto(
        UUID id, String titulo, String descricao,
        CategoriaResumo categoria, ProfissaoResumo profissao, BigDecimal quantidade, int ajustePct,
        long valorCentavos, BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct, Dinheiro.Split split,
        StatusBico status, LocalDate data, String bairro, String cidade, String endereco, Double distanciaKm,
        Pessoa fornecedor, Pessoa prestador, Integer nota, List<String> acoes, Instant criadoEm,
        Instant prazoCancelamento, Instant prazoContestacao, Contestacao contestacao) {

    public record CategoriaResumo(String id, String nome, String unidade) {}

    /** Nulo quando o bico foi publicado só com a categoria. */
    public record ProfissaoResumo(String id, String nome) {}

    /** foto: id do arquivo da foto de perfil (GET /arquivos/{id}), ou nulo. */
    public record Pessoa(UUID id, String nome, String telefone, UUID foto) {}

    /** Só para as partes e o suporte. "decisao": LIBERADO ou ESTORNADO, depois que o suporte decide. */
    public record Contestacao(String motivo, String descricao, Instant criadaEm, String resposta, Instant respondidaEm,
                              String decisao, String observacaoSuporte, Instant decididaEm) {}
}
