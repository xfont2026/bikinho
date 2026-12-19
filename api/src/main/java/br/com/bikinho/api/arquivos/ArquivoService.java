package br.com.bikinho.api.arquivos;

import br.com.bikinho.api.comum.ApiException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Fotos e certificados: valida, limpa, grava no armazenamento e registra na tabela arquivo. */
@Service
public class ArquivoService {

    private static final Logger log = LoggerFactory.getLogger(ArquivoService.class);
    static final int MAX_PDF = 5 * 1024 * 1024;

    private final Armazenamento armazenamento;
    private final JdbcClient jdbc;

    ArquivoService(Armazenamento armazenamento, JdbcClient jdbc) {
        this.armazenamento = armazenamento;
        this.jdbc = jdbc;
    }

    public record ArquivoInfo(UUID id, TipoArquivo tipo, String conteudoTipo, Integer largura, Integer altura,
                              String titulo, Instant criadoEm) {}

    public record Conteudo(byte[] dados, String tipo, boolean pdf) {}

    /** Guarda uma foto (a de perfil substitui a anterior) ou um certificado. PDF só vale para certificado. */
    @Transactional
    public ArquivoInfo salvar(UUID dono, TipoArquivo tipo, byte[] dados, String titulo) {
        if (dados == null || dados.length == 0) {
            throw ApiException.invalido("arquivo_vazio", "Escolha um arquivo para enviar.");
        }
        if (tipo == TipoArquivo.FOTO) {
            listar(dono, TipoArquivo.FOTO).forEach(a -> apagar(dono, a.id()));
        } else if (contar(dono, tipo) >= tipo.maximo) {
            throw ApiException.conflito("arquivos_demais", tipo == TipoArquivo.PORTFOLIO
                    ? "O portfólio aceita até " + tipo.maximo + " fotos. Apague uma para enviar outra."
                    : "Você pode enviar até " + tipo.maximo + " certificados.");
        }
        UUID id = UUID.randomUUID();
        byte[] gravar;
        String conteudoTipo;
        Integer largura = null, altura = null;
        if (tipo == TipoArquivo.CERTIFICADO && ehPdf(dados)) {
            if (dados.length > MAX_PDF) {
                throw ApiException.invalido("arquivo_grande_demais", "O PDF pode ter até 5 MB.");
            }
            gravar = dados;
            conteudoTipo = "application/pdf";
        } else {
            var img = Imagens.processar(dados, tipo.maxLado);
            gravar = img.jpeg();
            conteudoTipo = "image/jpeg";
            largura = img.largura();
            altura = img.altura();
        }
        String chave = tipo.name().toLowerCase() + "/" + dono + "/" + id + (conteudoTipo.equals("application/pdf") ? ".pdf" : ".jpg");
        armazenamento.gravar(chave, gravar, conteudoTipo);
        aoDesfazer(() -> armazenamento.apagar(chave));
        int ordem = jdbc.sql("SELECT coalesce(max(ordem), 0) + 1 FROM arquivo WHERE dono_id = ? AND tipo = ?")
                .params(dono, tipo.name()).query(Integer.class).single();
        jdbc.sql("""
                INSERT INTO arquivo (id, dono_id, tipo, chave, conteudo_tipo, tamanho, largura, altura, titulo, ordem)
                VALUES (:id, :dono, :tipo, :chave, :ct, :tam, :w, :h, :titulo, :ordem)
                """).param("id", id).param("dono", dono).param("tipo", tipo.name()).param("chave", chave)
                .param("ct", conteudoTipo).param("tam", gravar.length).param("w", largura).param("h", altura)
                .param("titulo", titulo == null || titulo.isBlank() ? null : titulo.strip()).param("ordem", ordem).update();
        return info(id).orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<ArquivoInfo> listar(UUID dono, TipoArquivo tipo) {
        return jdbc.sql("""
                SELECT id, tipo, conteudo_tipo, largura, altura, titulo, criado_em FROM arquivo
                WHERE dono_id = ? AND tipo = ? ORDER BY ordem, criado_em
                """).params(dono, tipo.name()).query(ArquivoService::info).list();
    }

    private Optional<ArquivoInfo> info(UUID id) {
        return jdbc.sql("SELECT id, tipo, conteudo_tipo, largura, altura, titulo, criado_em FROM arquivo WHERE id = ?")
                .param(id).query(ArquivoService::info).optional();
    }

    /** Apaga do banco e, depois do commit, do armazenamento. Só o dono apaga. */
    @Transactional
    public void apagar(UUID dono, UUID id) {
        String chave = jdbc.sql("DELETE FROM arquivo WHERE id = ? AND dono_id = ? RETURNING chave").params(id, dono)
                .query(String.class).optional().orElseThrow(() -> ApiException.naoEncontrado("Arquivo"));
        depoisDoCommit(() -> armazenamento.apagar(chave));
    }

    /** Exclusão de conta: tudo da pessoa sai do banco e do armazenamento. */
    @Transactional
    public void apagarTudo(UUID dono) {
        List<String> chaves = jdbc.sql("DELETE FROM arquivo WHERE dono_id = ? RETURNING chave").param(dono).query(String.class).list();
        depoisDoCommit(() -> chaves.forEach(armazenamento::apagar));
    }

    /**
     * O arquivo, se quem pede pode vê-lo: foto e portfólio de conta ativa para qualquer um; certificado só para o dono
     * e o admin. Para os outros, "não encontrado" (não revela que existe).
     */
    @Transactional(readOnly = true)
    public Optional<Conteudo> conteudo(UUID id, UUID quem, boolean admin) {
        record Linha(UUID dono, TipoArquivo tipo, String chave, String conteudoTipo, String status) {}
        var linha = jdbc.sql("""
                SELECT a.dono_id, a.tipo, a.chave, a.conteudo_tipo, u.status FROM arquivo a JOIN usuario u ON u.id = a.dono_id
                WHERE a.id = ?
                """).param(id).query((rs, i) -> new Linha(rs.getObject("dono_id", UUID.class), TipoArquivo.valueOf(rs.getString("tipo")),
                        rs.getString("chave"), rs.getString("conteudo_tipo"), rs.getString("status"))).optional();
        if (linha.isEmpty()) return Optional.empty();
        var l = linha.get();
        boolean dono = l.dono().equals(quem);
        boolean pode = dono || admin || (l.tipo().publico() && "ATIVO".equals(l.status()));
        if (!pode) return Optional.empty();
        return armazenamento.ler(l.chave()).map(b -> new Conteudo(b, l.conteudoTipo(), l.conteudoTipo().equals("application/pdf")));
    }

    private int contar(UUID dono, TipoArquivo tipo) {
        return jdbc.sql("SELECT count(*) FROM arquivo WHERE dono_id = ? AND tipo = ?").params(dono, tipo.name())
                .query(Integer.class).single();
    }

    static boolean ehPdf(byte[] dados) {
        return dados.length > 5 && Arrays.equals(Arrays.copyOf(dados, 5), "%PDF-".getBytes());
    }

    private static ArquivoInfo info(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new ArquivoInfo(rs.getObject("id", UUID.class), TipoArquivo.valueOf(rs.getString("tipo")),
                rs.getString("conteudo_tipo"), (Integer) rs.getObject("largura"), (Integer) rs.getObject("altura"),
                rs.getString("titulo"), rs.getTimestamp("criado_em").toInstant());
    }

    private static void depoisDoCommit(Runnable r) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    r.run();
                } catch (RuntimeException e) {
                    log.warn("Não deu para apagar arquivo do armazenamento: {}", e.getMessage());
                }
            }
        });
    }

    /** Se o registro no banco falhar, o arquivo recém-gravado não fica órfão no armazenamento. */
    private static void aoDesfazer(Runnable r) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    try {
                        r.run();
                    } catch (RuntimeException e) {
                        log.warn("Arquivo órfão no armazenamento: {}", e.getMessage());
                    }
                }
            }
        });
    }
}
