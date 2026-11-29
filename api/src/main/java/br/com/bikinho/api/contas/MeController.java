package br.com.bikinho.api.contas;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/me")
class MeController {

    private final ContaService contas;

    MeController(ContaService contas) {
        this.contas = contas;
    }

    record MeDto(UUID id, TipoUsuario tipo, String nome, String telefone, String email, boolean cadastroCompleto) {
        static MeDto de(Usuario u) {
            return new MeDto(u.getId(), u.getTipo(), u.getNome(), u.getTelefone(), u.getEmail(), u.cadastroCompleto());
        }
    }

    record PedidoCadastro(@NotNull TipoUsuario tipo, @NotBlank @Size(max = 80) String nome,
                          @Email @Size(max = 120) String email, boolean consentimento) {}

    record PedidoDados(@NotBlank @Size(max = 80) String nome, @Email @Size(max = 120) String email) {}

    @GetMapping
    MeDto me(@AuthenticationPrincipal Jwt jwt) {
        return MeDto.de(contas.buscar(UsuarioAtual.id(jwt)));
    }

    @PostMapping("/cadastro")
    MeDto cadastro(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoCadastro p) {
        return MeDto.de(contas.completarCadastro(UsuarioAtual.id(jwt), p.tipo(), p.nome(), p.email(), p.consentimento()));
    }

    @PutMapping
    MeDto atualizar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PedidoDados p) {
        return MeDto.de(contas.atualizar(UsuarioAtual.id(jwt), p.nome(), p.email()));
    }
}
