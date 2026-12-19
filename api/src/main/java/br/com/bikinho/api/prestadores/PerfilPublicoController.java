package br.com.bikinho.api.prestadores;

import br.com.bikinho.api.comum.ApiException;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Perfil do prestador para quem vai contratar: qualquer pessoa logada vê, sem contato nem endereço. */
@RestController
class PerfilPublicoController {

    private final PrestadorService prestadores;

    PerfilPublicoController(PrestadorService prestadores) {
        this.prestadores = prestadores;
    }

    @GetMapping("/prestadores/{id}")
    PrestadorService.PerfilPublico perfil(@PathVariable UUID id) {
        return prestadores.perfilPublico(id).orElseThrow(() -> ApiException.naoEncontrado("Prestador"));
    }
}
