package br.com.bikinho.api.pagamentos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.bikinho.api.comum.ApiException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Cobrança nova vai para o provedor ativo; estorno segue o provedor de cada pagamento. */
class GatewaysTest {

    final FakePagamentoGateway fake = new FakePagamentoGateway();
    final PagamentoGateway mp = mock(PagamentoGateway.class);

    Gateways com(String ativo) {
        when(mp.provedor()).thenReturn("mercadopago");
        return new Gateways(List.of(fake, mp), ativo);
    }

    Pagamento de(String provedor) {
        return new Pagamento(UUID.randomUUID(), UUID.randomUUID(), provedor, 100, 10, 90);
    }

    @Test
    void pagamentoAntigoDoFakeEstornaPeloFakeMesmoComMercadoPagoAtivo() {
        var g = com("mercadopago");
        assertThat(g.atual()).isSameAs(mp);
        assertThat(g.de(de("fake"))).isSameAs(fake);
        assertThat(g.de(de("mercadopago"))).isSameAs(mp);
    }

    @Test
    void provedorQueNaoEstaCarregadoDaErroLegivel() {
        var g = com("mercadopago");
        assertThatThrownBy(() -> g.de(de("stripe")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getStatusCode().value()).isEqualTo(502));
        assertThatThrownBy(() -> com("stripe")).isInstanceOf(IllegalStateException.class);
    }
}
