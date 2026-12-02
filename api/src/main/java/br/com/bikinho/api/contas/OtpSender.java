package br.com.bikinho.api.contas;

/** Envia o código de login: "log" (desenvolvimento) ou "twilio" (SMS). WhatsApp pode entrar aqui depois. */
public interface OtpSender {
    void enviar(String telefone, String codigo);
}
