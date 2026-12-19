package br.com.bikinho.api.arquivos;

import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.contas.UsuarioAtual;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import br.com.bikinho.api.contas.TipoUsuario;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrega fotos e certificados. Aberto sem login porque &lt;img&gt; não manda o token: foto e portfólio saem para quem
 * tem o id (uuid aleatório); certificado só com o token do dono ou do admin.
 */
@RestController
class ArquivoController {

    private final ArquivoService arquivos;

    ArquivoController(ArquivoService arquivos) {
        this.arquivos = arquivos;
    }

    @GetMapping("/arquivos/{id}")
    ResponseEntity<byte[]> arquivo(@PathVariable UUID id, Authentication auth) {
        boolean logado = auth instanceof JwtAuthenticationToken;
        UUID quem = logado ? UsuarioAtual.id(auth) : null;
        boolean admin = logado && UsuarioAtual.tipo(auth) == TipoUsuario.ADMIN;
        var c = arquivos.conteudo(id, quem, admin).orElseThrow(() -> ApiException.naoEncontrado("Arquivo"));
        var r = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(c.tipo()))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox");
        if (c.pdf()) {
            return r.cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("certificado.pdf").build().toString())
                    .body(c.dados());
        }
        return r.cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate()).body(c.dados());
    }
}
