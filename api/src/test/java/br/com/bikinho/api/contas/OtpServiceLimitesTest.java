package br.com.bikinho.api.contas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.bikinho.api.comum.ApiException;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Cada teto barra o envio antes de gastar SMS. */
class OtpServiceLimitesTest {

    static final String TEL = "5511988881020";
    static final String IP = "203.0.113.7";
    final OtpCodigoRepository repo = mock(OtpCodigoRepository.class);
    final OtpSender sender = mock(OtpSender.class);
    final JdbcClient jdbc = mock(JdbcClient.class, RETURNS_DEEP_STUBS);
    OtpService otp;

    @BeforeEach
    void preparar() {
        otp = new OtpService(repo, sender, jdbc, ContaRevisao.DESLIGADA, Duration.ofMinutes(5), 5, Duration.ofSeconds(60), 5, 10, 20, 2000);
        when(repo.findFirstByTelefoneOrderByCriadoEmDesc(TEL)).thenReturn(Optional.empty());
    }

    String codigoDoErro(Runnable r) {
        try {
            r.run();
        } catch (ApiException e) {
            assertThat(e.getStatusCode().value()).isIn(429, 503);
            return (String) e.getBody().getProperties().get("codigo");
        }
        throw new AssertionError("esperava erro");
    }

    @Test
    void dentroDosLimitesEnviaEGuardaOIp() {
        assertThat(otp.enviar(TEL, IP)).hasSize(6);
        verify(sender).enviar(eq(TEL), anyString());
        verify(repo).save(any(OtpCodigo.class));
    }

    @Test
    void tetoPorTelefoneNaHoraENoDia() {
        when(repo.countByTelefoneAndCriadoEmAfter(eq(TEL), any())).thenReturn(5L);
        assertThat(codigoDoErro(() -> otp.enviar(TEL, IP))).isEqualTo("otp_limite_telefone");
        verify(sender, never()).enviar(anyString(), anyString());
    }

    @Test
    void tetoPorIp() {
        when(repo.countByIpAndCriadoEmAfter(eq(IP), any())).thenReturn(20L);
        assertThat(codigoDoErro(() -> otp.enviar(TEL, IP))).isEqualTo("otp_limite_ip");
        verify(sender, never()).enviar(anyString(), anyString());
    }

    @Test
    void tetoGlobalDoDiaSuspendeOEnvio() {
        when(repo.countByCriadoEmAfter(any())).thenReturn(2000L);
        assertThat(codigoDoErro(() -> otp.enviar(TEL, IP))).isEqualTo("otp_indisponivel");
        verify(sender, never()).enviar(anyString(), anyString());
    }

    @Test
    void zeroDesligaOLimite() {
        otp = new OtpService(repo, sender, jdbc, ContaRevisao.DESLIGADA, Duration.ofMinutes(5), 5, Duration.ofSeconds(60), 0, 0, 0, 0);
        when(repo.countByTelefoneAndCriadoEmAfter(eq(TEL), any())).thenReturn(999L);
        when(repo.countByCriadoEmAfter(any())).thenReturn(999_999L);
        otp.enviar(TEL, IP);
        verify(sender).enviar(eq(TEL), anyString());
    }

    @Test
    void mascaraOTelefoneNoLog() {
        assertThat(OtpService.mascarar(TEL)).isEqualTo("*********1020");
    }

    @Test
    void comVerifyQuemConfereEhOProvedorEAsTentativasContamDoMesmoJeito() {
        var otpLocal = new OtpCodigo(TEL, IP, "hash-de-um-codigo-que-ninguem-recebeu", java.time.Instant.now().plusSeconds(300));
        when(repo.findFirstByTelefoneOrderByCriadoEmDesc(TEL)).thenReturn(Optional.of(otpLocal));
        when(sender.codigoProprio()).thenReturn(true);
        when(sender.conferir(TEL, "111111")).thenReturn(false);
        when(sender.conferir(TEL, "222222")).thenReturn(true);

        assertThat(codigoInvalido(() -> otp.validar(TEL, "111111"))).isTrue();
        otp.validar(TEL, " 222222 ");
        assertThat(otpLocal.tentativas).isEqualTo(2);
        assertThat(otpLocal.usado).isTrue();
    }

    static boolean codigoInvalido(Runnable r) {
        try {
            r.run();
            return false;
        } catch (ApiException e) {
            return e.getStatusCode().value() == 401;
        }
    }
}
