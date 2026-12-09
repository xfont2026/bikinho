-- Contestação: o bico fica parado em EM_CONTESTACAO até o suporte decidir entre liberar e estornar.
ALTER TABLE bico DROP CONSTRAINT bico_status_ck;
ALTER TABLE bico ADD CONSTRAINT bico_status_ck
    CHECK (status IN ('ABERTO', 'AGUARDANDO_PAGAMENTO', 'ACEITO', 'CONCLUIDO', 'EM_CONTESTACAO', 'PAGO', 'CANCELADO'));

CREATE TABLE contestacao (
    id                 uuid PRIMARY KEY,
    bico_id            uuid         NOT NULL UNIQUE REFERENCES bico (id),
    autor_id           uuid         NOT NULL REFERENCES usuario (id),
    motivo             varchar(30)  NOT NULL CHECK (motivo IN ('NAO_COMPARECEU', 'SERVICO_INCOMPLETO', 'SERVICO_MAL_FEITO', 'OUTRO')),
    descricao          varchar(500) NOT NULL,
    resposta           varchar(500),
    respondida_em      timestamptz,
    decisao            varchar(20) CHECK (decisao IN ('LIBERADO', 'ESTORNADO')),
    observacao_suporte varchar(500),
    decidida_por       uuid REFERENCES usuario (id),
    decidida_em        timestamptz,
    criada_em          timestamptz  NOT NULL DEFAULT now()
);

-- Como o dinheiro foi cobrado no provedor: "split" (cai direto no prestador) ou "retencao" (fica retido até liberar).
ALTER TABLE pagamento ADD COLUMN modalidade varchar(20);

-- Geocodificação por CEP: cada CEP é consultado uma vez (ViaCEP + geocoder) e fica guardado.
CREATE TABLE cep_geo (
    cep           varchar(8) PRIMARY KEY,
    logradouro    varchar(160),
    bairro        varchar(60),
    cidade        varchar(60) NOT NULL,
    uf            varchar(2)  NOT NULL,
    lat           double precision,
    lng           double precision,
    precisao      varchar(10) CHECK (precisao IN ('rua', 'bairro', 'cidade')),
    consultado_em timestamptz NOT NULL DEFAULT now()
);
