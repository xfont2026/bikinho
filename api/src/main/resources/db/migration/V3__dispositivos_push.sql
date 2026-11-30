-- Aparelhos que recebem push (token do Expo). Um token pertence a um usuário por vez:
-- se outra pessoa entrar no mesmo celular, o token passa para ela.
CREATE TABLE dispositivo_push (
    token         varchar(200) PRIMARY KEY,
    usuario_id    uuid        NOT NULL REFERENCES usuario (id),
    plataforma    varchar(10) NOT NULL CHECK (plataforma IN ('ios', 'android')),
    criado_em     timestamptz NOT NULL DEFAULT now(),
    atualizado_em timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX dispositivo_push_usuario_idx ON dispositivo_push (usuario_id);
