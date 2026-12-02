package br.com.bikinho.api.contas;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.time.Duration;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
class AuthController {

    static final String COOKIE = "bikinho_refresh";

    private final ContaService contas;
    private final TokenService tokens;
    private final UsuarioRepository usuarios;
    private final boolean cookieSeguro;
    private final boolean mostrarCodigo;

    AuthController(ContaService contas, TokenService tokens, UsuarioRepository usuarios,
                   @Value("${bikinho.jwt.refresh-cookie-secure}") boolean cookieSeguro,
                   @Value("${bikinho.otp.mostrar-codigo:false}") boolean mostrarCodigo,
                   @Value("${bikinho.otp.sender}") String otpSender) {
        this.contas = contas;
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.cookieSeguro = cookieSeguro;
        // só faz sentido quando o código não sai de verdade (sender "log"); com SMS/WhatsApp, nunca
        this.mostrarCodigo = mostrarCodigo && "log".equals(otpSender);
        if (this.mostrarCodigo) {
            LoggerFactory.getLogger(AuthController.class)
                    .warn("[DEV] /auth/otp devolve o código na resposta (bikinho.otp.mostrar-codigo). Nunca ligue em produção.");
        }
    }

    record PedidoOtp(@NotBlank String telefone) {}

    record PedidoToken(@NotBlank String telefone, @NotBlank @Pattern(regexp = "\\d{6}") String codigo) {}

    record PedidoRefresh(String refreshToken) {}

    /** codigoDev só vem preenchido no modo de desenvolvimento; em produção a resposta é vazia. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RespostaOtp(String codigoDev) {}

    /** O app guarda o refreshToken no SecureStore; o portal usa o cookie HttpOnly e pode ignorar o campo. */
    record RespostaToken(String accessToken, String tipo, long expiraEm, String refreshToken) {}

    @PostMapping("/otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    RespostaOtp otp(@Valid @RequestBody PedidoOtp p, HttpServletRequest req) {
        // Atrás do proxy, getRemoteAddr já vem do X-Forwarded-For (forward-headers-strategy); o proxy precisa sobrescrevê-lo.
        String codigo = contas.enviarCodigo(p.telefone(), req.getRemoteAddr());
        return new RespostaOtp(mostrarCodigo ? codigo : null);
    }

    @PostMapping("/token")
    ResponseEntity<RespostaToken> token(@Valid @RequestBody PedidoToken p) {
        return responder(contas.entrar(p.telefone(), p.codigo()));
    }

    @PostMapping("/refresh")
    ResponseEntity<RespostaToken> refresh(@RequestBody(required = false) PedidoRefresh p,
                                          @CookieValue(name = COOKIE, required = false) String cookie) {
        String rt = p != null && p.refreshToken() != null ? p.refreshToken() : cookie;
        return responder(tokens.renovar(rt, usuarios));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@RequestBody(required = false) PedidoRefresh p,
                                @CookieValue(name = COOKIE, required = false) String cookie) {
        tokens.revogar(p != null && p.refreshToken() != null ? p.refreshToken() : cookie);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie(null, Duration.ZERO).toString()).build();
    }

    private ResponseEntity<RespostaToken> responder(TokenService.Tokens t) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(t.refreshToken(), t.refreshTtl()).toString())
                .body(new RespostaToken(t.accessToken(), "Bearer", t.expiraEmSegundos(), t.refreshToken()));
    }

    private ResponseCookie cookie(String valor, Duration ttl) {
        return ResponseCookie.from(COOKIE, valor == null ? "" : valor)
                .httpOnly(true).secure(cookieSeguro).sameSite("Strict")
                .path("/api/v1/auth").maxAge(ttl).build();
    }
}
