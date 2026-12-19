package br.com.bikinho.api.arquivos;

import java.net.URI;
import java.util.Optional;
import br.com.bikinho.api.comum.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/**
 * Cloudflare R2 pela API compatível com S3. O bucket é privado: nada é servido direto do R2, tudo passa pela API,
 * que decide quem pode ver cada arquivo. Endpoint: https://ID-DA-CONTA.r2.cloudflarestorage.com (ou outro S3, como o
 * MinIO dos testes, por bikinho.arquivos.r2.endpoint).
 */
@Component
@ConditionalOnProperty(name = "bikinho.arquivos.armazenamento", havingValue = "r2")
class R2Armazenamento implements Armazenamento {

    private static final Logger log = LoggerFactory.getLogger(R2Armazenamento.class);

    /** Nulo enquanto as chaves do R2 não estão no .env: a API sobe, e só o envio de arquivos responde 503. */
    private final S3Client s3;
    private final String bucket;

    R2Armazenamento(@Value("${bikinho.arquivos.r2.endpoint:}") String endpoint,
                    @Value("${bikinho.arquivos.r2.account-id:}") String contaId,
                    @Value("${bikinho.arquivos.r2.access-key-id:}") String chaveId,
                    @Value("${bikinho.arquivos.r2.secret-access-key:}") String segredo,
                    @Value("${bikinho.arquivos.r2.bucket}") String bucket) {
        this.bucket = bucket;
        boolean semEndpoint = endpoint.isBlank() && contaId.isBlank();
        if (semEndpoint || chaveId.isBlank() || segredo.isBlank()) {
            log.error("Armazenamento R2 sem configuração (BIKINHO_R2_ACCOUNT_ID, BIKINHO_R2_ACCESS_KEY_ID, "
                    + "BIKINHO_R2_SECRET_ACCESS_KEY): envio de fotos e certificados desligado.");
            this.s3 = null;
            return;
        }
        String url = endpoint.isBlank() ? "https://" + contaId + ".r2.cloudflarestorage.com" : endpoint;
        this.s3 = S3Client.builder()
                .endpointOverride(URI.create(url))
                .region(Region.of("auto"))
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(chaveId, segredo)))
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }

    private S3Client s3() {
        if (s3 == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "armazenamento_nao_configurado",
                    "O envio de fotos ainda não está disponível. Tente mais tarde.");
        }
        return s3;
    }

    @Override
    public void gravar(String chave, byte[] dados, String tipoConteudo) {
        s3().putObject(b -> b.bucket(bucket).key(chave).contentType(tipoConteudo), RequestBody.fromBytes(dados));
    }

    @Override
    public Optional<byte[]> ler(String chave) {
        if (s3 == null) return Optional.empty();
        try {
            return Optional.of(s3().getObjectAsBytes(b -> b.bucket(bucket).key(chave)).asByteArray());
        } catch (NoSuchKeyException e) {
            return Optional.empty();
        }
    }

    @Override
    public void apagar(String chave) {
        s3().deleteObject(b -> b.bucket(bucket).key(chave));
    }
}
