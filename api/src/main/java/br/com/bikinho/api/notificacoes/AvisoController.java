package br.com.bikinho.api.notificacoes;

import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.contas.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** O que o prestador quer receber no celular: bicos novos (liga/desliga) e horário de silêncio. */
@RestController
@RequestMapping("/me/avisos")
class AvisoController {

    private final AvisoBicosNovos avisos;

    AvisoController(AvisoBicosNovos avisos) {
        this.avisos = avisos;
    }

    /** silencioInicio/silencioFim em horas cheias (0–23), os dois nulos para não ter silêncio. */
    record PreferenciasAviso(@NotNull Boolean bicosNovos,
                             @Min(0) @Max(23) Integer silencioInicio,
                             @Min(0) @Max(23) Integer silencioFim) {}

    @GetMapping
    PreferenciasAviso ler(@AuthenticationPrincipal Jwt jwt) {
        var p = avisos.preferencias(UsuarioAtual.id(jwt));
        return new PreferenciasAviso(p.bicosNovos(), p.silencioInicio(), p.silencioFim());
    }

    @PutMapping
    PreferenciasAviso salvar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PreferenciasAviso p) {
        if ((p.silencioInicio() == null) != (p.silencioFim() == null)
                || (p.silencioInicio() != null && p.silencioInicio().equals(p.silencioFim()))) {
            throw ApiException.invalido("silencio_invalido", "Informe início e fim diferentes, ou nenhum dos dois.");
        }
        avisos.salvar(UsuarioAtual.id(jwt), new AvisoBicosNovos.Preferencias(p.bicosNovos(), p.silencioInicio(), p.silencioFim()));
        return ler(jwt);
    }
}
