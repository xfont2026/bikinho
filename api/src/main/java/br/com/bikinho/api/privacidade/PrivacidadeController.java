package br.com.bikinho.api.privacidade;

import br.com.bikinho.api.contas.UsuarioAtual;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/me")
class PrivacidadeController {

    private final PrivacidadeService privacidade;

    PrivacidadeController(PrivacidadeService privacidade) {
        this.privacidade = privacidade;
    }

    /** Cópia dos próprios dados (LGPD art. 18, II). */
    @GetMapping("/dados")
    ResponseEntity<Map<String, Object>> dados(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"meus-dados-bikinho.json\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(privacidade.exportar(UsuarioAtual.id(jwt)));
    }

    /** Exclui a conta (LGPD art. 18, VI; exigência da App Store e da Play Store). Os tokens deixam de valer na hora. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void excluir(@AuthenticationPrincipal Jwt jwt) {
        privacidade.excluir(UsuarioAtual.id(jwt));
    }
}
