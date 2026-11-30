package br.com.bikinho.api.notificacoes;

import br.com.bikinho.api.contas.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** O app registra aqui o token de push do aparelho ao entrar e o remove ao sair. */
@RestController
@RequestMapping("/me/dispositivos")
class DispositivoController {

    private final DispositivoService dispositivos;

    DispositivoController(DispositivoService dispositivos) {
        this.dispositivos = dispositivos;
    }

    record PedidoDispositivo(@NotBlank @Pattern(regexp = "Expo(nent)?PushToken\\[[A-Za-z0-9_-]{10,160}]") String token,
                             @NotBlank @Pattern(regexp = "ios|android") String plataforma) {}

    record PedidoRemocao(@NotBlank String token) {}

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void registrar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoDispositivo p) {
        dispositivos.registrar(UsuarioAtual.id(jwt), p.token(), p.plataforma());
    }

    /** POST em vez de DELETE: o token vai no corpo, não na URL. */
    @PostMapping("/remover")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remover(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoRemocao p) {
        dispositivos.remover(UsuarioAtual.id(jwt), p.token());
    }
}
