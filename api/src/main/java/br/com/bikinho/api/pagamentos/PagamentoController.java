package br.com.bikinho.api.pagamentos;

import br.com.bikinho.api.contas.UsuarioAtual;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PagamentoController {

    private final PagamentoService pagamentos;

    PagamentoController(PagamentoService pagamentos) {
        this.pagamentos = pagamentos;
    }

    record PagamentoDto(UUID id, UUID bicoId, String provedor, Pagamento.Status status,
                        long valorTotalCentavos, long comissaoCentavos, long repasseCentavos,
                        String checkoutUrl, String pixCopiaECola, String pixQrBase64, java.time.Instant pixExpiraEm) {
        static PagamentoDto de(Pagamento p) {
            boolean pendente = p.getStatus() == Pagamento.Status.PENDENTE;
            return new PagamentoDto(p.getId(), p.getBicoId(), p.getProvedor(), p.getStatus(),
                    p.getValorTotalCentavos(), p.getComissaoCentavos(), p.getRepasseCentavos(), p.getCheckoutUrl(),
                    pendente ? p.getPixCopiaECola() : null, pendente ? p.getPixQrBase64() : null, pendente ? p.getPixExpiraEm() : null);
        }
    }

    @PostMapping("/bicos/{id}/pagamento")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('FORNECEDOR')")
    PagamentoDto pagar(Authentication auth, @PathVariable UUID id) {
        return PagamentoDto.de(pagamentos.iniciar(UsuarioAtual.id(auth), id));
    }

    @GetMapping("/bicos/{id}/pagamento")
    PagamentoDto ver(Authentication auth, @PathVariable UUID id) {
        return PagamentoDto.de(pagamentos.ultimo(UsuarioAtual.id(auth), id));
    }

    /** O estado do pagamento só muda por aqui (ou pela resposta síncrona do gateway), nunca pelo front. */
    @PostMapping("/webhooks/pagamentos/{provedor}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void webhook(@PathVariable String provedor, @RequestHeader Map<String, String> cabecalhos,
                 @RequestParam Map<String, String> parametros, @RequestBody(required = false) String corpo) {
        pagamentos.webhook(provedor, cabecalhos, parametros, corpo == null ? "" : corpo);
    }
}
