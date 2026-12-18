package br.com.bikinho.api.bicos;

import br.com.bikinho.api.comum.Cursor;
import br.com.bikinho.api.comum.Pagina;
import br.com.bikinho.api.contas.TipoUsuario;
import br.com.bikinho.api.contas.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/bicos")
class BicoController {

    private final BicoService bicos;
    private final MatchService match;
    private final BicoMapper mapper;

    BicoController(BicoService bicos, MatchService match, BicoMapper mapper) {
        this.bicos = bicos;
        this.match = match;
        this.mapper = mapper;
    }

    record PedidoBico(@NotBlank String categoriaId, @NotBlank @Size(max = 80) String titulo, @Size(max = 300) String descricao,
                      @NotNull @DecimalMin("0.01") BigDecimal quantidade, @Min(-30) @Max(30) int ajustePct,
                      @NotNull LocalDate data,
                      @NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
                      @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
                      @Pattern(regexp = "\\d{8}") String cep, @NotBlank @Size(max = 60) String bairro,
                      @NotBlank @Size(max = 60) String cidade, @NotBlank @Size(max = 160) String endereco,
                      @Size(max = 60) String profissaoId) {}

    record PedidoConfirmacao(@Min(1) @Max(5) int nota, @Size(max = 300) String comentario) {}

    record PedidoContestacao(@NotNull BicoService.Motivo motivo, @NotBlank @Size(max = 500) String descricao) {}

    record PedidoResposta(@NotBlank @Size(max = 500) String resposta) {}

    record Proximos(List<BicoDto> itens, int foraDoRaio) {}

    record PrestadoresNoRaio(int total, List<MatchService.PrestadorNoRaio> prestadores) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FORNECEDOR')")
    BicoDto criar(Authentication auth, @Valid @RequestBody PedidoBico p) {
        var u = UsuarioAtual.id(auth);
        Bico b = bicos.criar(u, new BicoService.NovoBico(p.categoriaId(), p.titulo(), p.descricao(), p.quantidade(), p.ajustePct(),
                p.data(), p.lat(), p.lng(), p.cep(), p.bairro(), p.cidade(), p.endereco(), p.profissaoId()));
        return mapper.dto(b, u, TipoUsuario.FORNECEDOR, null);
    }

    @GetMapping("/proximos")
    @PreAuthorize("hasRole('PRESTADOR')")
    Proximos proximos(Authentication auth, @RequestParam(required = false) String categoria,
                      @RequestParam(defaultValue = "false") boolean somenteHabilidades,
                      @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limite) {
        var u = UsuarioAtual.id(auth);
        var itens = match.proximos(u, categoria, somenteHabilidades, Math.min(limite, 100)).stream()
                .map(p -> mapper.dto(bicos.visivel(u, TipoUsuario.PRESTADOR, p.bicoId()), u, TipoUsuario.PRESTADOR, p.distanciaKm()))
                .toList();
        return new Proximos(itens, match.abertosForaDoRaio(u));
    }

    /** Fornecedor: bicos que publicou. Prestador: bicos que reservou ou executou. */
    @GetMapping("/meus")
    @PreAuthorize("hasAnyRole('FORNECEDOR','PRESTADOR')")
    Pagina<BicoDto> meus(Authentication auth, @RequestParam(required = false) String cursor,
                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limite) {
        var u = UsuarioAtual.id(auth);
        var tipo = UsuarioAtual.tipo(auth);
        int lim = Math.min(limite, 100);
        List<Bico> l = bicos.meus(u, tipo, Cursor.decodificar(cursor), lim);
        String prox = l.size() == lim ? new Cursor(l.getLast().getCriadoEm(), l.getLast().getId()).codificar() : null;
        return new Pagina<>(l.stream().map(b -> dto(b, u, tipo)).toList(), prox);
    }

    @GetMapping("/{id}")
    BicoDto ver(Authentication auth, @PathVariable UUID id) {
        var u = UsuarioAtual.id(auth);
        var tipo = UsuarioAtual.tipo(auth);
        return dto(bicos.visivel(u, tipo, id), u, tipo);
    }

    @GetMapping("/{id}/prestadores-no-raio")
    @PreAuthorize("hasAnyRole('FORNECEDOR','ADMIN')")
    PrestadoresNoRaio prestadoresNoRaio(Authentication auth, @PathVariable UUID id) {
        Bico b = bicos.visivel(UsuarioAtual.id(auth), UsuarioAtual.tipo(auth), id);
        var l = match.prestadoresNoRaio(b.getLat(), b.getLng(), b.getCategoriaId());
        return new PrestadoresNoRaio(l.size(), l);
    }

    @PostMapping("/{id}/aceitar")
    @PreAuthorize("hasRole('PRESTADOR')")
    BicoDto aceitar(Authentication auth, @PathVariable UUID id) {
        return dto(bicos.aceitar(UsuarioAtual.id(auth), id), auth);
    }

    /** Antes do pagamento, ou depois dele (o contratante é estornado). O bico volta a ficar aberto. */
    @PostMapping("/{id}/desistir")
    @PreAuthorize("hasRole('PRESTADOR')")
    BicoDto desistir(Authentication auth, @PathVariable UUID id) {
        return dto(bicos.liberar(UsuarioAtual.id(auth), id), auth);
    }

    @PostMapping("/{id}/recusar-prestador")
    @PreAuthorize("hasRole('FORNECEDOR')")
    BicoDto recusarPrestador(Authentication auth, @PathVariable UUID id) {
        return dto(bicos.liberar(UsuarioAtual.id(auth), id), auth);
    }

    @PostMapping("/{id}/concluir")
    @PreAuthorize("hasRole('PRESTADOR')")
    BicoDto concluir(Authentication auth, @PathVariable UUID id) {
        return dto(bicos.concluir(UsuarioAtual.id(auth), id), auth);
    }

    @PostMapping("/{id}/confirmar")
    @PreAuthorize("hasRole('FORNECEDOR')")
    BicoDto confirmar(Authentication auth, @PathVariable UUID id, @Valid @RequestBody PedidoConfirmacao p) {
        return dto(bicos.confirmar(UsuarioAtual.id(auth), id, p.nota(), p.comentario()), auth);
    }

    @PostMapping("/{id}/cancelar")
    @PreAuthorize("hasRole('FORNECEDOR')")
    BicoDto cancelar(Authentication auth, @PathVariable UUID id) {
        return dto(bicos.cancelar(UsuarioAtual.id(auth), id), auth);
    }

    /** Fornecedor contesta um bico concluído (dentro do prazo) ou um bico pago cuja data passou sem conclusão. */
    @PostMapping("/{id}/contestar")
    @PreAuthorize("hasRole('FORNECEDOR')")
    BicoDto contestar(Authentication auth, @PathVariable UUID id, @Valid @RequestBody PedidoContestacao p) {
        return dto(bicos.contestar(UsuarioAtual.id(auth), id, p.motivo(), p.descricao()), auth);
    }

    @PostMapping("/{id}/contestacao/resposta")
    @PreAuthorize("hasRole('PRESTADOR')")
    BicoDto responderContestacao(Authentication auth, @PathVariable UUID id, @Valid @RequestBody PedidoResposta p) {
        return dto(bicos.responderContestacao(UsuarioAtual.id(auth), id, p.resposta()), auth);
    }

    private BicoDto dto(Bico b, Authentication auth) {
        return dto(b, UsuarioAtual.id(auth), UsuarioAtual.tipo(auth));
    }

    private BicoDto dto(Bico b, UUID u, TipoUsuario tipo) {
        Double dist = tipo == TipoUsuario.PRESTADOR ? match.distanciaKm(u, b.getId()).orElse(null) : null;
        return mapper.dto(b, u, tipo, dist);
    }
}
