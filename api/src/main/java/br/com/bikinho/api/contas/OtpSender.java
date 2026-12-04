package br.com.bikinho.api.contas;

/** Envia o código de login: "log" (desenvolvimento) ou "twilio" (SMS). WhatsApp pode entrar aqui depois. */
public interface OtpSender {

    /** Envia o código. Quem gera o próprio código ({@link #codigoProprio()}) ignora o recebido. */
    void enviar(String telefone, String codigo);

    /** true quando o provedor gera e confere o código (Twilio Verify); a API então não guarda o código. */
    default boolean codigoProprio() {
        return false;
    }

    /** Confere o código no provedor. Só é chamado quando {@link #codigoProprio()} é true. */
    default boolean conferir(String telefone, String codigo) {
        throw new UnsupportedOperationException();
    }
}
