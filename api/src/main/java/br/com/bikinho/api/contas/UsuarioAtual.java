package br.com.bikinho.api.contas;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

public final class UsuarioAtual {

    private UsuarioAtual() {}

    public static UUID id(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }

    public static UUID id(Authentication auth) {
        return UUID.fromString(auth.getName());
    }

    /** Perfil carregado do banco pelo conversor de JWT; nulo enquanto o cadastro não foi concluído. */
    public static TipoUsuario tipo(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .map(a -> TipoUsuario.valueOf(a.substring(5)))
                .findFirst().orElse(null);
    }
}
