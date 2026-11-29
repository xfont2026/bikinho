package br.com.bikinho.api.comum;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/** Cursor opaco de paginação: (criado_em, id) da última linha devolvida. */
public record Cursor(Instant criadoEm, UUID id) {

    public String codificar() {
        String bruto = criadoEm.toString() + "|" + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bruto.getBytes(StandardCharsets.UTF_8));
    }

    public static Cursor decodificar(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            String[] p = new String(Base64.getUrlDecoder().decode(valor), StandardCharsets.UTF_8).split("\\|");
            return new Cursor(Instant.parse(p[0]), UUID.fromString(p[1]));
        } catch (RuntimeException e) {
            throw ApiException.invalido("cursor_invalido", "Cursor de paginação inválido.");
        }
    }
}
