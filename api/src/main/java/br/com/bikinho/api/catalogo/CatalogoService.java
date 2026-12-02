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
    private final TaxaRepository taxas;

    CatalogoService(CategoriaRepository categorias, TaxaRepository taxas) {
        this.categorias = categorias;
        this.taxas = taxas;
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
