package br.com.bikinho.api.enderecos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.bikinho.api.TestcontainersConfiguration;
import br.com.bikinho.api.comum.ApiException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** CEP → ViaCEP → Nominatim (os dois de mentira, num servidor local) → cep_geo. */
@SpringBootTest(properties = {"bikinho.otp.sender=teste", "bikinho.push.sender=teste", "bikinho.geo.geocoder=nominatim"})
@Import({TestcontainersConfiguration.class, br.com.bikinho.api.OtpCapturado.class, br.com.bikinho.api.PushCapturado.class})
class EnderecoServiceTest {

    static final List<String> chamadas = new CopyOnWriteArrayList<>();
    static final HttpServer falso = subir();

    static HttpServer subir() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            s.createContext("/", ex -> {
                String q = ex.getRequestURI().getRawQuery();
                String caminho = ex.getRequestURI().getPath();
                chamadas.add(caminho + (q == null ? "" : "?" + q));
                String resp = switch (caminho) {
                    case "/ws/04010000/json/" -> """
                            {"cep":"04010-000","logradouro":"Rua Domingos de Morais","bairro":"Vila Mariana","localidade":"São Paulo","uf":"SP"}""";
                    case "/ws/99999999/json/" -> "{\"erro\": \"true\"}";
                    case "/ws/13000000/json/" -> "{\"cep\":\"13000-000\",\"logradouro\":\"\",\"bairro\":\"\",\"localidade\":\"Campinas\",\"uf\":\"SP\"}";
                    // só acha a rua da Vila Mariana; Campinas só no nível da cidade
                    case "/search" -> q.contains("street=Rua") ? "[{\"lat\":\"-23.5891\",\"lon\":\"-46.6345\"}]"
                            : q.contains("city=Campinas") && !q.contains("street") ? "[{\"lat\":\"-22.9\",\"lon\":\"-47.06\"}]" : "[]";
                    case "/reverse" -> """
                            {"address":{"suburb":"Vila Mariana","city":"São Paulo","ISO3166-2-lvl4":"BR-SP","postcode":"04010-000"}}""";
                    default -> "{}";
                };
                byte[] b = resp.getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().add("Content-Type", "application/json");
                ex.sendResponseHeaders(200, b.length);
                ex.getResponseBody().write(b);
                ex.close();
            });
            s.start();
            return s;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry r) {
        String url = "http://127.0.0.1:" + falso.getAddress().getPort();
        r.add("bikinho.geo.viacep-url", () -> url);
        r.add("bikinho.geo.nominatim-url", () -> url);
    }

    @AfterAll
    static void descer() {
        falso.stop(0);
    }

    @Autowired EnderecoService enderecos;
    @Autowired JdbcClient jdbc;

    @BeforeEach
    void limpar() {
        jdbc.sql("TRUNCATE cep_geo").update();
        chamadas.clear();
    }

    @Test
    void cepViraEnderecoECoordenadaEFicaGuardado() {
        var e = enderecos.porCep("04010-000");
        assertThat(e.logradouro()).isEqualTo("Rua Domingos de Morais");
        assertThat(e.bairro()).isEqualTo("Vila Mariana");
        assertThat(e.cidade()).isEqualTo("São Paulo");
        assertThat(e.lat()).isEqualTo(-23.5891);
        assertThat(e.precisao()).isEqualTo("rua");
        assertThat(chamadas).hasSize(2);

        assertThat(enderecos.porCep("04010000")).isEqualTo(e);
        assertThat(chamadas).hasSize(2); // segunda vez vem do banco
    }

    @Test
    void semRuaNemBairroCaiParaACidade() {
        var e = enderecos.porCep("13000000");
        assertThat(e.cidade()).isEqualTo("Campinas");
        assertThat(e.precisao()).isEqualTo("cidade");
        assertThat(e.lat()).isEqualTo(-22.9);
    }

    @Test
    void cepInexistenteOuMalDigitado() {
        assertThatThrownBy(() -> enderecos.porCep("99999-999")).isInstanceOfSatisfying(ApiException.class,
                x -> assertThat(x.getStatusCode().value()).isEqualTo(404));
        assertThatThrownBy(() -> enderecos.porCep("123")).isInstanceOf(ApiException.class).hasMessageContaining("8 números");
    }

    @Test
    void gpsViraBairroECidade() {
        var l = enderecos.porCoordenada(-23.589, -46.634).orElseThrow();
        assertThat(l.bairro()).isEqualTo("Vila Mariana");
        assertThat(l.cidade()).isEqualTo("São Paulo");
        assertThat(l.uf()).isEqualTo("SP");
        assertThat(l.cep()).isEqualTo("04010000");
    }
}
