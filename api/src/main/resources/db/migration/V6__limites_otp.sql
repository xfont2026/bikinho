-- Limites de envio de código: por IP e total do dia (proteção de custo e contra disparo em massa de SMS).
ALTER TABLE otp_codigo ADD COLUMN ip varchar(45);
CREATE INDEX otp_codigo_ip_idx ON otp_codigo (ip, criado_em DESC);
CREATE INDEX otp_codigo_criado_idx ON otp_codigo (criado_em);
