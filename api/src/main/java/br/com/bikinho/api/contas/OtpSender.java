package br.com.bikinho.api.contas;

/** Envia o código de login. Implementações futuras: WhatsApp e SMS. */
public interface OtpSender {
    void enviar(String telefone, String codigo);
}
