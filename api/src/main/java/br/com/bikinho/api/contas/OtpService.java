package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.ApiException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Código de login por SMS. Cada SMS custa dinheiro e pode ser usado para importunar alguém, então o envio passa por
 * quatro limites, todos contados no banco (valem entre reinícios e com mais de uma instância da API):
 * intervalo entre pedidos e teto por hora/dia para o mesmo telefone, teto por IP e teto diário da plataforma.
 */
@Service
public class OtpService {

    private static final Logger log = LoggerFactory.getLogger(OtpService.class);

    private final SecureRandom random = new SecureRandom();
    private final OtpCodigoRepository repo;
    private final OtpSender sender;
    private final JdbcClient jdbc;
    private final Duration ttl;
    private final int maxTentativas;
    private final Duration intervaloReenvio;
    private final Limites limites;
    private final ContaRevisao revisao;

    /** Tetos de envio. Zero desliga o limite (útil em teste). */
    public record Limites(int porTelefoneHora, int porTelefoneDia, int porIpHora, int globalDia) {}

    OtpService(OtpCodigoRepository repo, OtpSender sender, JdbcClient jdbc, ContaRevisao revisao,
               @Value("${bikinho.otp.ttl}") Duration ttl,
               @Value("${bikinho.otp.max-tentativas}") int maxTentativas,
               @Value("${bikinho.otp.intervalo-reenvio}") Duration intervaloReenvio,
               @Value("${bikinho.otp.limites.por-telefone-hora}") int porTelefoneHora,
               @Value("${bikinho.otp.limites.por-telefone-dia}") int porTelefoneDia,
               @Value("${bikinho.otp.limites.por-ip-hora}") int porIpHora,
               @Value("${bikinho.otp.limites.global-dia}") int globalDia) {
        this.repo = repo;
        this.sender = sender;
        this.jdbc = jdbc;
        this.ttl = ttl;
        this.maxTentativas = maxTentativas;
        this.intervaloReenvio = intervaloReenvio;
        this.limites = new Limites(porTelefoneHora, porTelefoneDia, porIpHora, globalDia);
        this.revisao = revisao;
    }

    /** Gera, guarda (só o hash) e envia o código. Devolve o código para o modo de desenvolvimento poder mostrá-lo. */
    @Transactional
    public String enviar(String telefone, String ip) {
        // Serializa pedidos do mesmo telefone: dois cliques simultâneos não furam o intervalo nem os tetos.
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtext(?))").param("otp:" + telefone).query().singleRow();
        Instant agora = Instant.now();

        repo.findFirstByTelefoneOrderByCriadoEmDesc(telefone)
                .filter(u -> u.criadoEm.isAfter(agora.minus(intervaloReenvio)))
                .ifPresent(u -> { throw muitos("otp_aguarde", "Aguarde um minuto para pedir um novo código."); });
        if (excede(limites.porTelefoneHora(), repo.countByTelefoneAndCriadoEmAfter(telefone, agora.minus(Duration.ofHours(1))))
                || excede(limites.porTelefoneDia(), repo.countByTelefoneAndCriadoEmAfter(telefone, agora.minus(Duration.ofDays(1))))) {
            log.warn("Limite de códigos por telefone atingido: {}", mascarar(telefone));
            throw muitos("otp_limite_telefone", "Muitos códigos pedidos para este número. Tente de novo mais tarde.");
        }
        if (ip != null && excede(limites.porIpHora(), repo.countByIpAndCriadoEmAfter(ip, agora.minus(Duration.ofHours(1))))) {
            log.warn("Limite de códigos por IP atingido: {}", ip);
            throw muitos("otp_limite_ip", "Muitos códigos pedidos a partir desta rede. Tente de novo mais tarde.");
        }
        if (excede(limites.globalDia(), repo.countByCriadoEmAfter(agora.minus(Duration.ofDays(1))))) {
            // teto de custo da plataforma: algo fora do normal (ataque ou bug); precisa de alguém olhando
            log.error("Teto diário de SMS da plataforma atingido ({}). Envio de códigos suspenso até baixar.", limites.globalDia());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "otp_indisponivel",
                    "O envio de códigos está temporariamente indisponível. Tente de novo em alguns minutos.");
        }

        if (revisao.eh(telefone)) {
            // conta da revisão das lojas: código fixo do .env, sem SMS; nada para devolver nem no modo de desenvolvimento
            repo.save(new OtpCodigo(telefone, ip, Hashes.sha256(telefone + ":" + revisao.codigo()), agora.plus(ttl)));
            log.info("Código pedido para a conta de revisão das lojas (sem SMS).");
            return null;
        }
        String codigo = "%06d".formatted(random.nextInt(1_000_000));
        repo.save(new OtpCodigo(telefone, ip, Hashes.sha256(telefone + ":" + codigo), agora.plus(ttl)));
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
        boolean confere = codigo != null && (sender.codigoProprio() && !revisao.eh(telefone)
                ? sender.conferir(telefone, codigo.trim())
                : Hashes.iguais(otp.codigoHash, Hashes.sha256(telefone + ":" + codigo.trim())));
        if (!confere) {
            throw codigoInvalido();
        }
        otp.usado = true;
    }

    /** Os limites olham no máximo 24 h para trás; o resto é só dado pessoal guardado sem motivo (LGPD). */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    @Transactional
    public void limpar() {
        int n = repo.apagarAntesDe(Instant.now().minus(Duration.ofDays(2)));
        if (n > 0) log.info("Códigos de login antigos apagados: {}", n);
    }

    private static boolean excede(int teto, long usados) {
        return teto > 0 && usados >= teto;
    }

    private static ApiException muitos(String codigo, String detalhe) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, codigo, detalhe);
    }

    static String mascarar(String telefone) {
        return telefone.length() > 4 ? "*".repeat(telefone.length() - 4) + telefone.substring(telefone.length() - 4) : "****";
    }

    private static ApiException codigoInvalido() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "otp_invalido", "Código inválido ou expirado. Peça um novo código.");
    }
}
