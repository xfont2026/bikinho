package br.com.bikinho.api.arquivos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.bikinho.api.comum.ApiException;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** O mesmo código que fala com o R2, contra um S3 de mentira (adobe/s3mock) num container. */
@Testcontainers
class R2ArmazenamentoTests {

    @Container
    static final GenericContainer<?> S3 = new GenericContainer<>("adobe/s3mock:4.7.0")
            .withEnv("COM_ADOBE_TESTING_S3MOCK_STORE_INITIAL_BUCKETS", "bikinho-teste")
            .withExposedPorts(9090)
            .waitingFor(Wait.forHttp("/").forPort(9090).forStatusCodeMatching(c -> c < 500));

    static String url() {
        return "http://" + S3.getHost() + ":" + S3.getMappedPort(9090);
    }

    @Test
    void gravaLeEApaga() {
        var r2 = new R2Armazenamento(url(), "", "teste", "teste", "bikinho-teste");
        r2.gravar("foto/u1/a.jpg", new byte[] {1, 2, 3}, "image/jpeg");
        assertThat(r2.ler("foto/u1/a.jpg")).hasValueSatisfying(b -> assertThat(b).containsExactly(1, 2, 3));
        r2.apagar("foto/u1/a.jpg");
        assertThat(r2.ler("foto/u1/a.jpg")).isEmpty();
        assertThat(r2.ler("nao/existe.jpg")).isEmpty();
    }

    @Test
    void semChavesSobeMasRecusaEnvio() {
        var r2 = new R2Armazenamento("", "", "", "", "bikinho-teste");
        assertThat(r2.ler("qualquer")).isEmpty();
        assertThatThrownBy(() -> r2.gravar("x", new byte[] {1}, "image/jpeg"))
                .isInstanceOf(ApiException.class).hasMessageContaining("armazenamento_nao_configurado");
    }
}
