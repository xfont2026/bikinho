package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.contas.UsuarioAtual;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Conta onde o prestador recebe. No Mercado Pago, ele autoriza o Bikinho a cobrar em nome dele (OAuth). */
@RestController
class RecebimentoController {

    private final RecebimentoService recebimento;

    RecebimentoController(RecebimentoService recebimento) {
        this.recebimento = recebimento;
    }

    record UrlConexao(String url) {}

    @GetMapping("/prestadores/me/recebimento")
    @PreAuthorize("hasRole('PRESTADOR')")
    RecebimentoService.Situacao situacao(@AuthenticationPrincipal Jwt jwt) {
        return recebimento.situacao(UsuarioAtual.id(jwt));
    }

    /** Devolve o endereço de autorização do provedor. "destino" diz para onde voltar: app (padrão) ou portal. */
    @PostMapping("/prestadores/me/recebimento/conectar")
    @PreAuthorize("hasRole('PRESTADOR')")
    UrlConexao conectar(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "app") String destino) {
        return new UrlConexao(recebimento.iniciarConexao(UsuarioAtual.id(jwt), destino));
    }

    @DeleteMapping("/prestadores/me/recebimento")
    @PreAuthorize("hasRole('PRESTADOR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void desconectar(@AuthenticationPrincipal Jwt jwt) {
        recebimento.desconectar(UsuarioAtual.id(jwt));
    }

    /** Público: o provedor redireciona o navegador para cá depois da autorização. */
    @GetMapping("/pagamentos/conexao/retorno")
    ResponseEntity<Void> retorno(@RequestParam(required = false) String code, @RequestParam(required = false) String state) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(recebimento.concluirConexao(state, code))).build();
    }
}
