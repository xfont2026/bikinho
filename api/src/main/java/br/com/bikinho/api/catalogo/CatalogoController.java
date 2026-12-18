package br.com.bikinho.api.catalogo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CatalogoController {

    private final CatalogoService catalogo;

    CatalogoController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    record CategoriaDto(String id, String nome, String unidade, long precoUnidadeCentavos, long minimoCentavos, String exemplos,
                        String grupo) {
        static CategoriaDto de(Categoria c) {
            return new CategoriaDto(c.getId(), c.getNome(), c.getUnidade(), c.getPrecoUnidadeCentavos(), c.getMinimoCentavos(),
                    c.getExemplos(), c.getGrupo());
        }
    }

    record PedidoEstimativa(@NotBlank String categoriaId, @NotNull @DecimalMin("0.01") BigDecimal quantidade,
                            @Min(-30) @Max(30) int ajustePct) {}

    @GetMapping("/categorias")
    List<CategoriaDto> categorias() {
        return catalogo.ativas().stream().map(CategoriaDto::de).toList();
    }

    /** Público, como /categorias: o catálogo de profissões aparece antes do login. */
    @GetMapping("/profissoes")
    List<CatalogoService.Grupo> profissoes() {
        return catalogo.grupos();
    }

    @PostMapping("/estimativas")
    CatalogoService.Estimativa estimar(@Valid @RequestBody PedidoEstimativa p) {
        return catalogo.estimar(p.categoriaId(), p.quantidade(), p.ajustePct());
    }
}
