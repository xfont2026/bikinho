package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.ApiException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Access token JWT curto + refresh token opaco e rotativo (guardado só como hash). */
@Service
public class TokenService {

    static final String EMISSOR = "bikinho-api";

    private final SecureRandom random = new SecureRandom();
    private final JwtEncoder encoder;
    private final RefreshTokenRepository refreshRepo;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    TokenService(JwtEncoder encoder, RefreshTokenRepository refreshRepo,
                 @Value("${bikinho.jwt.access-ttl}") Duration accessTtl,
                 @Value("${bikinho.jwt.refresh-ttl}") Duration refreshTtl) {
        this.encoder = encoder;
        this.refreshRepo = refreshRepo;
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
    }

    public record Tokens(String accessToken, long expiraEmSegundos, String refreshToken, Duration refreshTtl) {}

    @Transactional
    public Tokens emitir(Usuario u) {
        return emitir(u.getId(), UUID.randomUUID());
    }

    /** Troca um refresh token por um novo par. Reuso de um token já trocado revoga a família inteira. */
    @Transactional(noRollbackFor = ApiException.class)
    public Tokens renovar(String refreshToken, UsuarioRepository usuarios) {
        RefreshToken atual = refreshRepo.findByHash(Hashes.sha256(refreshToken == null ? "" : refreshToken))
                .orElseThrow(TokenService::invalido);
        Instant agora = Instant.now();
        if (atual.revogadoEm != null) {
            refreshRepo.revogarFamilia(atual.familia, agora);
            throw invalido();
        }
        if (atual.expiraEm.isBefore(agora)) {
            throw invalido();
        }
        atual.revogadoEm = agora;
        Usuario u = usuarios.findById(atual.usuarioId).filter(Usuario::ativo).orElseThrow(TokenService::invalido);
        return emitir(u.getId(), atual.familia);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void revogar(String refreshToken) {
        if (refreshToken == null) {
            return;
        }
        refreshRepo.findByHash(Hashes.sha256(refreshToken)).ifPresent(r -> refreshRepo.revogarFamilia(r.familia, Instant.now()));
    }

    private Tokens emitir(UUID usuarioId, UUID familia) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISSOR)
                .subject(usuarioId.toString())
                .issuedAt(agora)
                .expiresAt(agora.plus(accessTtl))
                .build();
        String access = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshRepo.save(new RefreshToken(usuarioId, familia, Hashes.sha256(refresh), agora.plus(refreshTtl)));
        return new Tokens(access, accessTtl.toSeconds(), refresh, refreshTtl);
    }

    private static ApiException invalido() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "refresh_invalido", "Sessão expirada. Entre novamente.");
    }
}
