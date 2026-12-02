-- Conta do provedor de pagamento conectada pelo prestador (OAuth do Mercado Pago). Tokens cifrados (AES-GCM).
CREATE TABLE conta_recebimento (
    usuario_id            uuid PRIMARY KEY REFERENCES usuario (id),
    provedor              varchar(30) NOT NULL,
    conta_externa         varchar(60) NOT NULL,
    access_token_cifrado  text        NOT NULL,
    refresh_token_cifrado text,
    expira_em             timestamptz,
    conectado_em          timestamptz NOT NULL DEFAULT now(),
    atualizado_em         timestamptz NOT NULL DEFAULT now()
);

-- "state" do OAuth: amarra o retorno do provedor ao prestador que pediu a conexão.
CREATE TABLE oauth_estado (
    estado     varchar(64) PRIMARY KEY,
    usuario_id uuid        NOT NULL REFERENCES usuario (id),
    destino    varchar(10) NOT NULL CHECK (destino IN ('app', 'portal')),
    expira_em  timestamptz NOT NULL
);

-- Quem recebe fica gravado no pagamento: o bico pode perder o prestador (desistência) e o estorno ainda precisa da conta dele.
ALTER TABLE pagamento ADD COLUMN recebedor_id     uuid REFERENCES usuario (id);
ALTER TABLE pagamento ADD COLUMN checkout_url     varchar(500);
ALTER TABLE pagamento ADD COLUMN pix_copia_e_cola text;
ALTER TABLE pagamento ADD COLUMN pix_qr_base64    text;
ALTER TABLE pagamento ADD COLUMN pix_expira_em    timestamptz;
