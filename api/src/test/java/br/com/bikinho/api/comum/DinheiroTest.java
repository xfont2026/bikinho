package br.com.bikinho.api.comum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class DinheiroTest {

    @Test
    void splitComTaxasDoPrototipo() {
        // bico de R$ 100: contratante paga 105, prestador recebe 88, plataforma fica com 17
        var s = Dinheiro.split(10_000, new BigDecimal("12"), new BigDecimal("5"));
        assertThat(s.contratantePagaCentavos()).isEqualTo(10_500);
        assertThat(s.prestadorRecebeCentavos()).isEqualTo(8_800);
        assertThat(s.plataformaCentavos()).isEqualTo(1_700);
    }

    @Test
    void arredondaMeioCentavoParaCima() {
        assertThat(Dinheiro.percentual(1_005, new BigDecimal("10"))).isEqualTo(101); // 100,5 → 101
    }

    @Test
    void normalizaTelefone() {
        assertThat(Telefones.normalizar("(11) 98888-1020")).isEqualTo("5511988881020");
        assertThat(Telefones.normalizar("+55 11 98888 1020")).isEqualTo("5511988881020");
        assertThatThrownBy(() -> Telefones.normalizar("1234")).isInstanceOf(ApiException.class);
    }
}
