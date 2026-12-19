package br.com.bikinho.api.arquivos;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Arquivos numa pasta local. Só para desenvolvimento e testes: em produção os bytes vão para o R2. */
@Component
@ConditionalOnProperty(name = "bikinho.arquivos.armazenamento", havingValue = "disco", matchIfMissing = true)
class DiscoArmazenamento implements Armazenamento {

    private final Path raiz;

    DiscoArmazenamento(@Value("${bikinho.arquivos.pasta}") String pasta) {
        this.raiz = Path.of(pasta).toAbsolutePath().normalize();
    }

    private Path caminho(String chave) {
        Path p = raiz.resolve(chave).normalize();
        if (!p.startsWith(raiz)) throw new IllegalArgumentException("Chave fora da pasta de arquivos");
        return p;
    }

    @Override
    public void gravar(String chave, byte[] dados, String tipoConteudo) {
        try {
            Path p = caminho(chave);
            Files.createDirectories(p.getParent());
            Files.write(p, dados);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Optional<byte[]> ler(String chave) {
        try {
            Path p = caminho(chave);
            return Files.exists(p) ? Optional.of(Files.readAllBytes(p)) : Optional.empty();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void apagar(String chave) {
        try {
            Files.deleteIfExists(caminho(chave));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
