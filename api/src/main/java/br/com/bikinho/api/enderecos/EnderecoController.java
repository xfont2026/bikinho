package br.com.bikinho.api.enderecos;

import br.com.bikinho.api.comum.ApiException;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Preenchimento de endereço no cadastro do bico e da área do prestador (exige login: o geocoder tem cota). */
@RestController
@RequestMapping("/enderecos")
class EnderecoController {

    private final EnderecoService enderecos;

    EnderecoController(EnderecoService enderecos) {
        this.enderecos = enderecos;
    }

    @GetMapping("/cep/{cep}")
    EnderecoService.Endereco porCep(@PathVariable String cep) {
        return enderecos.porCep(cep);
    }

    @GetMapping("/reverso")
    EnderecoService.Local reverso(@RequestParam @DecimalMin("-90") @DecimalMax("90") double lat,
                                  @RequestParam @DecimalMin("-180") @DecimalMax("180") double lng) {
        return enderecos.porCoordenada(lat, lng).orElseThrow(() -> ApiException.naoEncontrado("Local"));
    }
}
