package br.com.bikinho.api.prestadores;

import br.com.bikinho.api.contas.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/prestadores/me")
@PreAuthorize("hasRole('PRESTADOR')")
class PrestadorController {

    private final PrestadorService prestadores;

    PrestadorController(PrestadorService prestadores) {
        this.prestadores = prestadores;
    }

    record AreaDto(double lat, double lng, BigDecimal raioKm, String cep, String bairro, String cidade) {
        static AreaDto de(PrestadorArea a) {
            return new AreaDto(a.getLat(), a.getLng(), a.getRaioKm(), a.getCep(), a.getBairro(), a.getCidade());
        }
    }

    record PedidoArea(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
                      @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
                      @NotNull @DecimalMin("1") @DecimalMax("30") BigDecimal raioKm,
                      @Pattern(regexp = "\\d{8}") String cep,
                      @Size(max = 60) String bairro, @Size(max = 60) String cidade) {}

    record PedidoHabilidades(@NotNull Set<String> categorias) {}

    record PedidoProfissoes(@NotNull Set<String> profissoes) {}

    /** habilidades: categorias (preço, raio, avisos). profissoes: o que a pessoa faz; definem as habilidades. */
    record PerfilPrestadorDto(AreaDto area, List<String> habilidades, List<String> profissoes, PrestadorService.Reputacao reputacao) {}

    @GetMapping
    PerfilPrestadorDto perfil(@AuthenticationPrincipal Jwt jwt) {
        var id = UsuarioAtual.id(jwt);
        return new PerfilPrestadorDto(prestadores.area(id).map(AreaDto::de).orElse(null),
                prestadores.habilidades(id), prestadores.profissoes(id), prestadores.reputacao(id));
    }

    @PutMapping("/area")
    AreaDto area(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoArea p) {
        return AreaDto.de(prestadores.definirArea(UsuarioAtual.id(jwt), p.lat(), p.lng(), p.raioKm(), p.cep(), p.bairro(), p.cidade()));
    }

    @PutMapping("/profissoes")
    List<String> profissoes(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoProfissoes p) {
        return prestadores.definirProfissoes(UsuarioAtual.id(jwt), p.profissoes());
    }

    @PutMapping("/habilidades")
    List<String> habilidades(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoHabilidades p) {
        return prestadores.definirHabilidades(UsuarioAtual.id(jwt), p.categorias());
    }
}
