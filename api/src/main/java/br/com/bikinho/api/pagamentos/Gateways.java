package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.comum.ApiException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Novas cobranças vão para o provedor configurado; estorno, liberação e webhook seguem o provedor de cada pagamento.
 * Assim, trocar de provedor (ex.: fake → Mercado Pago) não deixa órfãos os pagamentos feitos antes.
 */
@Component
class Gateways {

    private final Map<String, PagamentoGateway> porProvedor;
    private final PagamentoGateway atual;

    Gateways(List<PagamentoGateway> todos, @Value("${bikinho.pagamento.provedor}") String provedor) {
        this.porProvedor = todos.stream().collect(Collectors.toUnmodifiableMap(PagamentoGateway::provedor, Function.identity()));
        this.atual = porProvedor.get(provedor);
        if (atual == null) {
            throw new IllegalStateException("Provedor de pagamento desconhecido: " + provedor + " (disponíveis: " + porProvedor.keySet() + ")");
        }
    }

    /** O provedor das novas cobranças e da conta de recebimento. */
    PagamentoGateway atual() { return atual; }

    /** O provedor que fez este pagamento. */
    PagamentoGateway de(Pagamento p) {
        var g = porProvedor.get(p.getProvedor());
        if (g == null) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "provedor_indisponivel",
                    "Este pagamento foi feito pelo provedor \"" + p.getProvedor() + "\", que não está ativo nesta API. Resolva pelo painel do provedor.");
        }
        return g;
    }

}
