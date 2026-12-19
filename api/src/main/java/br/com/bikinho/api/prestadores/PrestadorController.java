package br.com.bikinho.api.prestadores;

import br.com.bikinho.api.arquivos.ArquivoService;
import br.com.bikinho.api.arquivos.ArquivoService.ArquivoInfo;
import br.com.bikinho.api.arquivos.TipoArquivo;
import br.com.bikinho.api.comum.ApiException;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;

import br.com.bikinho.api.contas.UsuarioAtual;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/prestadores/me")
@PreAuthorize("hasRole('PRESTADOR')")
class PrestadorController {

    private final PrestadorService prestadores;
    private final ArquivoService arquivos;

    PrestadorController(PrestadorService prestadores, ArquivoService arquivos) {
        this.prestadores = prestadores;
        this.arquivos = arquivos;
    }

    record AreaDto(double lat, double lng, BigDecimal raioKm, String cep, String bairro, String cidade) {
        static AreaDto de(PrestadorArea a) {
            return new AreaDto(a.getLat(), a.getLng(), a.getRaioKm(), a.getCep(), a.getBairro(), a.getCidade());
        }
    }

    record PedidoArea(@NotNull @DecimalMin("-90") @DecimalMax("90") Double lat,
                      @NotNull @DecimalMin("-180") @DecimalMax("180") Double lng,
                      @NotNull @DecimalMin("1") @DecimalMax("30") BigDecimal raioKm,
                      @Pattern(regexp = "\\d{8}") String cep,
                      @Size(max = 60) String bairro, @Size(max = 60) String cidade) {}

    record PedidoHabilidades(@NotNull Set<String> categorias) {}

    record PedidoProfissoes(@NotNull Set<String> profissoes) {}

    /** habilidades: categorias (preço, raio, avisos). profissoes: o que a pessoa faz; definem as habilidades. */
    record PerfilPrestadorDto(AreaDto area, List<String> habilidades, List<String> profissoes, PrestadorService.Reputacao reputacao,
                              PrestadorService.PerfilProfissional profissional) {}

    record PedidoApresentacao(@Size(max = 600) String apresentacao, @Min(0) @Max(60) Integer anosExperiencia) {}

    record PedidoDisponivel(@NotNull Boolean disponivel) {}

    @GetMapping
    PerfilPrestadorDto perfil(@AuthenticationPrincipal Jwt jwt) {
        var id = UsuarioAtual.id(jwt);
        return new PerfilPrestadorDto(prestadores.area(id).map(AreaDto::de).orElse(null),
                prestadores.habilidades(id), prestadores.profissoes(id), prestadores.reputacao(id), prestadores.profissional(id));
    }

    @PutMapping("/apresentacao")
    PrestadorService.PerfilProfissional apresentacao(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoApresentacao p) {
        return prestadores.definirApresentacao(UsuarioAtual.id(jwt), p.apresentacao(), p.anosExperiencia());
    }

    /** Desligado: o prestador para de receber aviso de bico novo, e o perfil mostra que está sem agenda. */
    @PutMapping("/disponibilidade")
    PrestadorService.PerfilProfissional disponibilidade(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoDisponivel p) {
        return prestadores.definirDisponivel(UsuarioAtual.id(jwt), p.disponivel());
    }

    /** Foto de perfil: JPG ou PNG; a anterior é apagada. Os metadados (GPS etc.) saem na regravação. */
    @PutMapping(path = "/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ArquivoInfo foto(@AuthenticationPrincipal Jwt jwt, @RequestPart("arquivo") MultipartFile arquivo) {
        return arquivos.salvar(UsuarioAtual.id(jwt), TipoArquivo.FOTO, bytes(arquivo), null);
    }

    @DeleteMapping("/foto")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void apagarFoto(@AuthenticationPrincipal Jwt jwt) {
        var id = UsuarioAtual.id(jwt);
        arquivos.listar(id, TipoArquivo.FOTO).forEach(a -> arquivos.apagar(id, a.id()));
    }

    @PostMapping(path = "/portfolio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ArquivoInfo portfolio(@AuthenticationPrincipal Jwt jwt, @RequestPart("arquivo") MultipartFile arquivo,
                          @RequestParam(required = false) @Size(max = 80) String titulo) {
        return arquivos.salvar(UsuarioAtual.id(jwt), TipoArquivo.PORTFOLIO, bytes(arquivo), titulo);
    }

    /** Certificado de curso: PDF (até 5 MB) ou foto. Fica privado: os outros veem só o título, marcado como não conferido. */
    @PostMapping(path = "/certificados", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ArquivoInfo certificado(@AuthenticationPrincipal Jwt jwt, @RequestPart("arquivo") MultipartFile arquivo,
                            @RequestParam @NotBlank @Size(max = 80) String titulo) {
        return arquivos.salvar(UsuarioAtual.id(jwt), TipoArquivo.CERTIFICADO, bytes(arquivo), titulo);
    }

    /** Apaga uma foto do portfólio ou um certificado. */
    @DeleteMapping("/arquivos/{arquivoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void apagarArquivo(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID arquivoId) {
        arquivos.apagar(UsuarioAtual.id(jwt), arquivoId);
    }

    private static byte[] bytes(MultipartFile f) {
        try {
            return f.getBytes();
        } catch (java.io.IOException e) {
            throw ApiException.invalido("arquivo_invalido", "Não deu para ler o arquivo enviado.");
        }
    }

    @PutMapping("/area")
    AreaDto area(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoArea p) {
        return AreaDto.de(prestadores.definirArea(UsuarioAtual.id(jwt), p.lat(), p.lng(), p.raioKm(), p.cep(), p.bairro(), p.cidade()));
    }

    @PutMapping("/profissoes")
    List<String> profissoes(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoProfissoes p) {
        return prestadores.definirProfissoes(UsuarioAtual.id(jwt), p.profissoes());
    }

    @PutMapping("/habilidades")
    List<String> habilidades(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoHabilidades p) {
        return prestadores.definirHabilidades(UsuarioAtual.id(jwt), p.categorias());
    }
}
