package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.ApiException;
import br.com.bikinho.api.comum.Telefones;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContaService {

    private final UsuarioRepository usuarios;
    private final OtpService otp;
    private final TokenService tokens;
    private final Set<String> telefonesAdmin;
    private final String termosVersao;

    ContaService(UsuarioRepository usuarios, OtpService otp, TokenService tokens,
                 @Value("${bikinho.admin-telefones}") String telefonesAdmin,
                 @Value("${bikinho.termos-versao}") String termosVersao) {
        this.termosVersao = termosVersao;
        this.usuarios = usuarios;
        this.otp = otp;
        this.tokens = tokens;
        this.telefonesAdmin = Arrays.stream(telefonesAdmin.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(Telefones::normalizar).collect(Collectors.toSet());
    }

    public String enviarCodigo(String telefone, String ip) {
        return otp.enviar(Telefones.normalizar(telefone), ip);
    }

    /** Valida o código e devolve tokens. Telefone novo vira usuário com cadastro pendente. */
    @Transactional
    public TokenService.Tokens entrar(String telefoneBruto, String codigo) {
        String telefone = Telefones.normalizar(telefoneBruto);
        otp.validar(telefone, codigo);
        Usuario u = usuarios.findByTelefone(telefone).orElseGet(() -> usuarios.save(new Usuario(telefone)));
        if (!u.ativo()) {
            throw ApiException.proibido("Conta bloqueada ou excluída.");
        }
        if (telefonesAdmin.contains(telefone) && u.getTipo() != TipoUsuario.ADMIN) {
            u.completarCadastro(TipoUsuario.ADMIN, u.getNome() == null ? "Admin Bikinho" : u.getNome(), u.getEmail());
        }
        return tokens.emitir(u);
    }

    @Transactional
    public Usuario completarCadastro(UUID id, TipoUsuario tipo, String nome, String email, boolean consentimento) {
        Usuario u = buscar(id);
        if (u.cadastroCompleto()) {
            throw ApiException.conflito("cadastro_ja_completo", "Cadastro já foi concluído.");
        }
        if (tipo == TipoUsuario.ADMIN) {
            throw ApiException.proibido("Perfil admin não pode ser escolhido no cadastro.");
        }
        if (!consentimento) {
            throw ApiException.invalido("consentimento_obrigatorio", "É preciso aceitar os termos e a política de privacidade.");
        }
        u.completarCadastro(tipo, nome.trim(), email);
        u.aceitarTermos(termosVersao);
        return u;
    }

    @Transactional
    public Usuario atualizar(UUID id, String nome, String email) {
        Usuario u = buscar(id);
        u.atualizarDados(nome.trim(), email);
        return u;
    }

    @Transactional(readOnly = true)
    public Usuario buscar(UUID id) {
        return usuarios.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Usuário"));
    }
}
