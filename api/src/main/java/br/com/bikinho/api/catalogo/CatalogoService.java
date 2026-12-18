package br.com.bikinho.api.catalogo;

import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.comum.Dinheiro;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fonte única do preço estimado: o front só mostra o que esta classe calcula. */
@Service
@Transactional(readOnly = true)
public class CatalogoService {

    public static final int AJUSTE_MAX_PCT = 30;

    private final CategoriaRepository categorias;
    private final ProfissaoRepository profissoes;
    private final TaxaRepository taxas;

    CatalogoService(CategoriaRepository categorias, ProfissaoRepository profissoes, TaxaRepository taxas) {
        this.categorias = categorias;
        this.profissoes = profissoes;
        this.taxas = taxas;
    }

    public record ProfissaoCatalogo(String id, String nome, String categoriaId) {}

    public record Grupo(String nome, List<ProfissaoCatalogo> profissoes) {}

    /**
     * Profissões ativas de categorias ativas, juntas pelo grupo da categoria. Os grupos seguem a menor ordem das suas
     * categorias; dentro do grupo, a ordem da profissão e depois o nome.
     */
    public List<Grupo> grupos() {
        var cats = ativas();
        var porCategoria = new java.util.HashMap<String, Categoria>();
        cats.forEach(c -> porCategoria.put(c.getId(), c));
        var grupos = new java.util.LinkedHashMap<String, List<ProfissaoCatalogo>>();
        cats.forEach(c -> grupos.putIfAbsent(c.getGrupo(), new java.util.ArrayList<>()));
        profissoes.findAllByOrderByOrdemAscNomeAsc().stream()
                .filter(p -> p.isAtiva() && porCategoria.containsKey(p.getCategoriaId()))
                .forEach(p -> grupos.get(porCategoria.get(p.getCategoriaId()).getGrupo())
                        .add(new ProfissaoCatalogo(p.getId(), p.getNome(), p.getCategoriaId())));
        return grupos.entrySet().stream().filter(e -> !e.getValue().isEmpty())
                .map(e -> new Grupo(e.getKey(), List.copyOf(e.getValue()))).toList();
    }

    /** Profissão ativa e de categoria ativa: a única que um prestador escolhe ou um bico usa. */
    public Profissao profissaoAtiva(String id) {
        return profissoes.findById(id).filter(Profissao::isAtiva)
                .filter(p -> categorias.findById(p.getCategoriaId()).map(Categoria::isAtiva).orElse(false))
                .orElseThrow(() -> ApiException.invalido("profissao_invalida", "Profissão inexistente ou inativa."));
    }

    public java.util.Optional<Profissao> profissao(String id) {
        return id == null ? java.util.Optional.empty() : profissoes.findById(id);
    }

    public List<Categoria> ativas() {
        return categorias.findByAtivaTrueOrderByOrdemAscNomeAsc();
    }

    public Categoria categoriaAtiva(String id) {
        return categorias.findById(id).filter(Categoria::isAtiva)
                .orElseThrow(() -> ApiException.invalido("categoria_invalida", "Categoria inexistente ou inativa."));
    }

    public Taxa taxaVigente() {
        return taxas.findFirstByVigenteDesdeLessThanEqualOrderByVigenteDesdeDescIdDesc(Instant.now())
                .orElseThrow(() -> new IllegalStateException("Nenhuma taxa vigente configurada"));
    }

    public record Estimativa(String categoriaId, BigDecimal quantidade, int ajustePct, long baseCentavos, long valorCentavos,
                             BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct, Dinheiro.Split split) {}

    public Estimativa estimar(String categoriaId, BigDecimal quantidade, int ajustePct) {
        if (Math.abs(ajustePct) > AJUSTE_MAX_PCT) {
            throw ApiException.invalido("ajuste_fora_do_limite", "O ajuste no valor vai de -30% a +30%.");
        }
        if (quantidade == null || quantidade.signum() <= 0) {
            throw ApiException.invalido("quantidade_invalida", "A quantidade precisa ser maior que zero.");
        }
        Categoria c = categoriaAtiva(categoriaId);
        long bruto = BigDecimal.valueOf(c.getPrecoUnidadeCentavos()).multiply(quantidade).setScale(0, RoundingMode.HALF_UP).longValueExact();
        long base = Math.max(c.getMinimoCentavos(), bruto);
        long valor = base + Dinheiro.percentual(base, BigDecimal.valueOf(ajustePct));
        Taxa t = taxaVigente();
        return new Estimativa(c.getId(), quantidade, ajustePct, base, valor, t.getComissaoPrestadorPct(), t.getTaxaContratantePct(),
                Dinheiro.split(valor, t.getComissaoPrestadorPct(), t.getTaxaContratantePct()));
    }
}
