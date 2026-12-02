package br.com.bikinho.api.comum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Só celular brasileiro recebe código: fixo e estrangeiro custariam SMS à toa (ou caro). */
class TelefonesTest {

    @Test
    void aceitaCelularComOuSemPaisEMascara() {
        assertThat(Telefones.normalizar("(11) 98888-1020")).isEqualTo("5511988881020");
        assertThat(Telefones.normalizar("+55 21 99999-0000")).isEqualTo("5521999990000");
    }

    @Test
    void recusaFixoEstrangeiroEDddInvalido() {
        for (String t : new String[]{"(11) 3232-3565", "+1 415 555 0100", "+44 7700 900123", "(01) 98888-1020", "988881020", null}) {
            assertThatThrownBy(() -> Telefones.normalizar(t)).as(String.valueOf(t)).isInstanceOf(ApiException.class);
        }
    }
}
