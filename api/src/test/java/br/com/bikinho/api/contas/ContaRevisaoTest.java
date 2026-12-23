package br.com.bikinho.api.contas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.bikinho.api.comum.ApiException;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Conta da revisão das lojas: código fixo sem SMS, só para um número, e nunca para administrador. */
class ContaRevisaoTest {

    static final String TEL = "5511977776543";
    final OtpCodigoRepository repo = mock(OtpCodigoRepository.class);
    final OtpSender sender = mock(OtpSender.class);
    final JdbcClient jdbc = mock(JdbcClient.class, RETURNS_DEEP_STUBS);

    OtpService otp(ContaRevisao revisao) {
        return new OtpService(repo, sender, jdbc, revisao, Duration.ofMinutes(5), 5, Duration.ofSeconds(60), 5, 10, 20, 2000);
    }

    @Test
    void vaziaFicaDesligada() {
        ContaRevisao r = new ContaRevisao("", "", "11999990000");
        assertThat(r.eh(TEL)).isFalse();
    }

    @Test
    void configuracaoInvalidaFicaDesligadaSemDerrubarAApi() {
        String[][] invalidas = {
            {"11977776543", "", ""}, {"", "482913", ""}, {"11977776543", "000000", ""}, {"11977776543", "123456", ""},
            {"11977776543", "48291", ""}, {"1234", "482913", ""}, {"(11) 97777-6543", "482913", "11988880000, 11977776543"},
        };
        for (String[] c : invalidas) {
            assertThat(new ContaRevisao(c[0], c[1], c[2]).eh(TEL)).as("%s / %s", c[0], c[2]).isFalse();
        }
        assertThat(new ContaRevisao("11977776543", "482913", "11988880000").eh(TEL)).isTrue();
    }

    @Test
    void numeroDeRevisaoNaoGastaSmsEEntraComOCodigoFixo() {
        ContaRevisao r = new ContaRevisao("(11) 97777-6543", "482913", "11988880000");
        when(repo.findFirstByTelefoneOrderByCriadoEmDesc(TEL)).thenReturn(Optional.empty());
        OtpService s = otp(r);

        assertThat(s.enviar(TEL, "203.0.113.7")).isNull();
        verify(sender, never()).enviar(anyString(), anyString());
        ArgumentCaptor<OtpCodigo> salvo = ArgumentCaptor.forClass(OtpCodigo.class);
        verify(repo).save(salvo.capture());

        // mesmo com Twilio Verify (código gerado pela Twilio), o número de revisão confere pelo código fixo
        when(sender.codigoProprio()).thenReturn(true);
        when(repo.findFirstByTelefoneOrderByCriadoEmDesc(TEL)).thenReturn(Optional.of(salvo.getValue()));
        assertThatThrownBy(() -> s.validar(TEL, "111111")).isInstanceOf(ApiException.class);
        s.validar(TEL, "482913");
        assertThat(salvo.getValue().usado).isTrue();
        verify(sender, never()).conferir(any(), any());
    }

    @Test
    void outrosNumerosSeguemPorSms() {
        ContaRevisao r = new ContaRevisao("11977776543", "482913", "");
        String outro = "5511988881020";
        when(repo.findFirstByTelefoneOrderByCriadoEmDesc(outro)).thenReturn(Optional.empty());
        assertThat(otp(r).enviar(outro, null)).hasSize(6);
        verify(sender).enviar(org.mockito.ArgumentMatchers.eq(outro), anyString());
    }
}
