package br.com.bikinho.api.notificacoes;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SilencioTest {

    @Test
    void silencioAtravessaAMeiaNoite() {
        assertThat(AvisoBicosNovos.emSilencio(22, 7, 23)).isTrue();
        assertThat(AvisoBicosNovos.emSilencio(22, 7, 3)).isTrue();
        assertThat(AvisoBicosNovos.emSilencio(22, 7, 7)).isFalse();
        assertThat(AvisoBicosNovos.emSilencio(22, 7, 15)).isFalse();
    }

    @Test
    void silencioNoMesmoDiaESemSilencio() {
        assertThat(AvisoBicosNovos.emSilencio(12, 14, 13)).isTrue();
        assertThat(AvisoBicosNovos.emSilencio(12, 14, 14)).isFalse();
        assertThat(AvisoBicosNovos.emSilencio(null, null, 3)).isFalse();
    }
}
