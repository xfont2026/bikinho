-- O que o prestador quer receber no celular. Sem linha = padrão (avisos ligados, silêncio padrão da plataforma).
CREATE TABLE preferencia_aviso (
    usuario_id      uuid PRIMARY KEY REFERENCES usuario (id) ON DELETE CASCADE,
    bicos_novos     boolean  NOT NULL DEFAULT true,
    -- horas cheias no fuso da plataforma; os dois nulos = sem silêncio. 22 → 7 atravessa a meia-noite.
    silencio_inicio smallint CHECK (silencio_inicio BETWEEN 0 AND 23),
    silencio_fim    smallint CHECK (silencio_fim BETWEEN 0 AND 23),
    personalizado   boolean  NOT NULL DEFAULT false,
    -- último aviso de bico novo enviado: segura o próximo até passar o intervalo
    ultimo_aviso_em timestamptz,
    CHECK ((silencio_inicio IS NULL) = (silencio_fim IS NULL))
);

-- Bicos novos que chegaram no silêncio ou antes do intervalo: viram um resumo depois.
CREATE TABLE aviso_pendente (
    usuario_id   uuid NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    bico_id      uuid NOT NULL REFERENCES bico (id) ON DELETE CASCADE,
    distancia_km double precision NOT NULL,
    criado_em    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (usuario_id, bico_id)
);
