package br.com.bikinho.api.arquivos;

import java.util.Optional;

/**
 * Onde ficam os bytes de fotos e documentos. O banco guarda só a chave (tabela arquivo). Implementações: disco local
 * (desenvolvimento e testes) e Cloudflare R2 (produção), escolhidas por bikinho.arquivos.armazenamento.
 */
public interface Armazenamento {

    void gravar(String chave, byte[] dados, String tipoConteudo);

    Optional<byte[]> ler(String chave);

    void apagar(String chave);
}
