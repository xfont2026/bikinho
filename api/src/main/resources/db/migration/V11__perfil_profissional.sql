-- Perfil profissional do prestador: apresentação, experiência, disponibilidade, foto, portfólio e certificados.
-- Os bytes ficam no armazenamento (R2 em produção); aqui só a chave e os metadados.

CREATE TABLE prestador_perfil (
    usuario_id       uuid PRIMARY KEY REFERENCES usuario (id),
    apresentacao     varchar(600),
    anos_experiencia int,
    -- false: não recebe aviso de bico novo, e o perfil mostra "sem agenda no momento"
    disponivel       boolean     NOT NULL DEFAULT true,
    atualizado_em    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT prestador_perfil_anos_ck CHECK (anos_experiencia IS NULL OR anos_experiencia BETWEEN 0 AND 60)
);

-- FOTO (de perfil, uma por pessoa) e PORTFOLIO são públicos para quem está logado, pelo id (uuid aleatório).
-- CERTIFICADO só o dono e o suporte veem o arquivo; para os outros aparece só o título, como "não conferido".
CREATE TABLE arquivo (
    id            uuid PRIMARY KEY,
    dono_id       uuid         NOT NULL REFERENCES usuario (id),
    tipo          varchar(20)  NOT NULL,
    chave         varchar(200) NOT NULL UNIQUE,
    conteudo_tipo varchar(60)  NOT NULL,
    tamanho       int          NOT NULL,
    largura       int,
    altura        int,
    titulo        varchar(80),
    ordem         int          NOT NULL DEFAULT 0,
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT arquivo_tipo_ck CHECK (tipo IN ('FOTO', 'PORTFOLIO', 'CERTIFICADO'))
);
CREATE INDEX arquivo_dono_idx ON arquivo (dono_id, tipo, ordem);
CREATE UNIQUE INDEX arquivo_uma_foto_idx ON arquivo (dono_id) WHERE tipo = 'FOTO';
