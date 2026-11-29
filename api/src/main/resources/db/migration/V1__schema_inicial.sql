CREATE EXTENSION IF NOT EXISTS postgis;

-- Contas ---------------------------------------------------------------
CREATE TABLE usuario (
    id               uuid PRIMARY KEY,
    tipo             varchar(20),              -- FORNECEDOR, PRESTADOR, ADMIN; nulo até completar o cadastro
    nome             varchar(80),
    telefone         varchar(15)  NOT NULL UNIQUE, -- E.164 sem "+", ex.: 5511988881020
    email            varchar(120),
    status           varchar(20)  NOT NULL DEFAULT 'ATIVO',
    consentimento_em timestamptz,
    criado_em        timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT usuario_tipo_ck   CHECK (tipo IN ('FORNECEDOR', 'PRESTADOR', 'ADMIN')),
    CONSTRAINT usuario_status_ck CHECK (status IN ('ATIVO', 'BLOQUEADO', 'EXCLUIDO'))
);

CREATE TABLE otp_codigo (
    id          bigserial PRIMARY KEY,
    telefone    varchar(15) NOT NULL,
    codigo_hash varchar(64) NOT NULL,
    expira_em   timestamptz NOT NULL,
    tentativas  int         NOT NULL DEFAULT 0,
    usado       boolean     NOT NULL DEFAULT false,
    criado_em   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX otp_codigo_telefone_idx ON otp_codigo (telefone, criado_em DESC);

CREATE TABLE refresh_token (
    id          uuid PRIMARY KEY,
    usuario_id  uuid        NOT NULL REFERENCES usuario (id),
    familia     uuid        NOT NULL,
    hash        varchar(64) NOT NULL UNIQUE,
    expira_em   timestamptz NOT NULL,
    revogado_em timestamptz,
    criado_em   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX refresh_token_familia_idx ON refresh_token (familia);

-- Catálogo e taxas -----------------------------------------------------
CREATE TABLE categoria (
    id                     varchar(40) PRIMARY KEY,
    nome                   varchar(60) NOT NULL,
    unidade                varchar(20) NOT NULL,
    preco_unidade_centavos bigint      NOT NULL CHECK (preco_unidade_centavos >= 0),
    minimo_centavos        bigint      NOT NULL CHECK (minimo_centavos >= 0),
    ativa                  boolean     NOT NULL DEFAULT true
);

CREATE TABLE taxa (
    id                     bigserial PRIMARY KEY,
    comissao_prestador_pct numeric(5, 2) NOT NULL CHECK (comissao_prestador_pct BETWEEN 0 AND 40),
    taxa_contratante_pct   numeric(5, 2) NOT NULL CHECK (taxa_contratante_pct BETWEEN 0 AND 20),
    vigente_desde          timestamptz   NOT NULL DEFAULT now(),
    criado_por             uuid REFERENCES usuario (id)
);

-- Prestadores ----------------------------------------------------------
CREATE TABLE prestador_area (
    usuario_id    uuid PRIMARY KEY REFERENCES usuario (id),
    lat           double precision NOT NULL CHECK (lat BETWEEN -90 AND 90),
    lng           double precision NOT NULL CHECK (lng BETWEEN -180 AND 180),
    base          geography(Point, 4326) GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(lng, lat), 4326)::geography) STORED,
    raio_km       numeric(4, 1) NOT NULL CHECK (raio_km BETWEEN 1 AND 30),
    cep           varchar(8),
    bairro        varchar(60),
    cidade        varchar(60),
    atualizado_em timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX prestador_area_base_gix ON prestador_area USING gist (base);

CREATE TABLE prestador_habilidade (
    usuario_id   uuid        NOT NULL REFERENCES usuario (id),
    categoria_id varchar(40) NOT NULL REFERENCES categoria (id),
    PRIMARY KEY (usuario_id, categoria_id)
);

-- Bicos ----------------------------------------------------------------
CREATE TABLE bico (
    id                     uuid PRIMARY KEY,
    fornecedor_id          uuid          NOT NULL REFERENCES usuario (id),
    prestador_id           uuid REFERENCES usuario (id),
    categoria_id           varchar(40)   NOT NULL REFERENCES categoria (id),
    titulo                 varchar(80)   NOT NULL,
    descricao              varchar(300),
    quantidade             numeric(10, 2) NOT NULL CHECK (quantidade > 0),
    ajuste_pct             int           NOT NULL DEFAULT 0 CHECK (ajuste_pct BETWEEN -30 AND 30),
    valor_centavos         bigint        NOT NULL CHECK (valor_centavos > 0),
    -- taxas gravadas no momento da criação: mudar a taxa no admin não altera bicos já publicados
    comissao_prestador_pct numeric(5, 2) NOT NULL,
    taxa_contratante_pct   numeric(5, 2) NOT NULL,
    lat                    double precision NOT NULL CHECK (lat BETWEEN -90 AND 90),
    lng                    double precision NOT NULL CHECK (lng BETWEEN -180 AND 180),
    local                  geography(Point, 4326) GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(lng, lat), 4326)::geography) STORED,
    cep                    varchar(8),
    bairro                 varchar(60)   NOT NULL,
    cidade                 varchar(60)   NOT NULL,
    endereco               varchar(160)  NOT NULL,
    data                   date          NOT NULL,
    status                 varchar(25)   NOT NULL,
    concluido_em           timestamptz,
    criado_em              timestamptz   NOT NULL DEFAULT now(),
    atualizado_em          timestamptz   NOT NULL DEFAULT now(),
    versao                 bigint        NOT NULL DEFAULT 0,
    CONSTRAINT bico_status_ck CHECK (status IN ('ABERTO', 'AGUARDANDO_PAGAMENTO', 'ACEITO', 'CONCLUIDO', 'PAGO', 'CANCELADO'))
);
CREATE INDEX bico_local_gix ON bico USING gist (local);
CREATE INDEX bico_status_idx ON bico (status);
CREATE INDEX bico_fornecedor_idx ON bico (fornecedor_id, criado_em DESC, id);
CREATE INDEX bico_prestador_idx ON bico (prestador_id, criado_em DESC, id);

CREATE TABLE bico_evento (
    id          bigserial PRIMARY KEY,
    bico_id     uuid        NOT NULL REFERENCES bico (id),
    de_status   varchar(25),
    para_status varchar(25) NOT NULL,
    autor_id    uuid REFERENCES usuario (id), -- nulo = sistema
    quando      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX bico_evento_bico_idx ON bico_evento (bico_id, quando);

-- Pagamentos -----------------------------------------------------------
CREATE TABLE pagamento (
    id                   uuid PRIMARY KEY,
    bico_id              uuid        NOT NULL REFERENCES bico (id),
    provedor             varchar(30) NOT NULL,
    id_externo           varchar(100),
    valor_total_centavos bigint      NOT NULL,
    comissao_centavos    bigint      NOT NULL,
    repasse_centavos     bigint      NOT NULL,
    status               varchar(20) NOT NULL,
    criado_em            timestamptz NOT NULL DEFAULT now(),
    atualizado_em        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pagamento_status_ck CHECK (status IN ('PENDENTE', 'RETIDO', 'LIBERADO', 'ESTORNADO', 'FALHOU'))
);
CREATE INDEX pagamento_bico_idx ON pagamento (bico_id);
CREATE UNIQUE INDEX pagamento_externo_uk ON pagamento (provedor, id_externo);

-- Avaliações -----------------------------------------------------------
CREATE TABLE avaliacao (
    id          uuid PRIMARY KEY,
    bico_id     uuid     NOT NULL REFERENCES bico (id),
    autor_id    uuid     NOT NULL REFERENCES usuario (id),
    avaliado_id uuid     NOT NULL REFERENCES usuario (id),
    nota        smallint NOT NULL CHECK (nota BETWEEN 1 AND 5),
    comentario  varchar(300),
    criado_em   timestamptz NOT NULL DEFAULT now(),
    UNIQUE (bico_id, autor_id)
);
CREATE INDEX avaliacao_avaliado_idx ON avaliacao (avaliado_id);
