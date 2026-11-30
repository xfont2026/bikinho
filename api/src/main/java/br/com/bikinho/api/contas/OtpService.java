package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.ApiException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OtpService {

    private final SecureRandom random = new SecureRandom();
    private final OtpCodigoRepository repo;
    private final OtpSender sender;
    private final Duration ttl;
    private final int maxTentativas;
    private final Duration intervaloReenvio;

    OtpService(OtpCodigoRepository repo, OtpSender sender,
               @Value("${bikinho.otp.ttl}") Duration ttl,
               @Value("${bikinho.otp.max-tentativas}") int maxTentativas,
               @Value("${bikinho.otp.intervalo-reenvio}") Duration intervaloReenvio) {
        this.repo = repo;
        this.sender = sender;
        this.ttl = ttl;
        this.maxTentativas = maxTentativas;
        this.intervaloReenvio = intervaloReenvio;
    }

    /** Gera, guarda (só o hash) e envia o código. Devolve o código para o modo de desenvolvimento poder mostrá-lo. */
    @Transactional
    public String enviar(String telefone) {
        repo.findFirstByTelefoneOrderByCriadoEmDesc(telefone)
                .filter(u -> u.criadoEm.isAfter(Instant.now().minus(intervaloReenvio)))
                .ifPresent(u -> {
                    throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "otp_aguarde",
                            "Aguarde um minuto para pedir um novo código.");
                });
        String codigo = "%06d".formatted(random.nextInt(1_000_000));
        repo.save(new OtpCodigo(telefone, Hashes.sha256(telefone + ":" + codigo), Instant.now().plus(ttl)));
        sender.enviar(telefone, codigo);
        return codigo;
    }

    /** Valida e consome o código. As tentativas erradas são gravadas mesmo quando a validação falha. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = ApiException.class)
    public void validar(String telefone, String codigo) {
        OtpCodigo otp = repo.findFirstByTelefoneOrderByCriadoEmDesc(telefone)
                .filter(o -> !o.usado && o.expiraEm.isAfter(Instant.now()) && o.tentativas < maxTentativas)
                .orElseThrow(() -> codigoInvalido());
        otp.tentativas++;
        if (codigo == null || !Hashes.iguais(otp.codigoHash, Hashes.sha256(telefone + ":" + codigo.trim()))) {
            throw codigoInvalido();
        }
        otp.usado = true;
    }

    private static ApiException codigoInvalido() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "otp_invalido", "Código inválido ou expirado. Peça um novo código.");
    }
}
