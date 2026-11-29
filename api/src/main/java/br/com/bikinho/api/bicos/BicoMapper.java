package br.com.bikinho.api.bicos;

import br.com.bikinho.api.catalogo.CategoriaRepository;
import br.com.bikinho.api.contas.TipoUsuario;
import br.com.bikinho.api.contas.Usuario;
import br.com.bikinho.api.contas.UsuarioRepository;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class BicoMapper {

    private final BicoService servico;
    private final CategoriaRepository categorias;
    private final UsuarioRepository usuarios;
    private final JdbcClient jdbc;

    BicoMapper(BicoService servico, CategoriaRepository categorias, UsuarioRepository usuarios, JdbcClient jdbc) {
        this.servico = servico;
        this.categorias = categorias;
        this.usuarios = usuarios;
        this.jdbc = jdbc;
    }

    BicoDto dto(Bico b, UUID usuario, TipoUsuario tipo, Double distanciaKm) {
        var c = categorias.findById(b.getCategoriaId()).orElseThrow();
        boolean contato = servico.revelaContato(b, usuario) || tipo == TipoUsuario.ADMIN;
        Integer nota = jdbc.sql("SELECT nota FROM avaliacao WHERE bico_id = ? AND avaliado_id = ?")
                .params(b.getId(), b.getPrestadorId()).query(Integer.class).optional().orElse(null);
        return new BicoDto(b.getId(), b.getTitulo(), b.getDescricao(),
                new BicoDto.CategoriaResumo(c.getId(), c.getNome(), c.getUnidade()), b.getQuantidade(), b.getAjustePct(),
                b.getValorCentavos(), b.getComissaoPrestadorPct(), b.getTaxaContratantePct(), b.split(),
                b.getStatus(), b.getData(), b.getBairro(), b.getCidade(),
                contato || b.doFornecedor(usuario) ? b.getEndereco() : null, distanciaKm,
                pessoa(b.getFornecedorId(), contato), pessoa(b.getPrestadorId(), contato), nota,
                servico.acoes(b, usuario, tipo), b.getCriadoEm());
    }

    private BicoDto.Pessoa pessoa(UUID id, boolean contato) {
        if (id == null) {
            return null;
        }
        Usuario u = usuarios.findById(id).orElseThrow();
        return new BicoDto.Pessoa(u.getId(), u.getNome(), contato ? u.getTelefone() : null);
    }
}
