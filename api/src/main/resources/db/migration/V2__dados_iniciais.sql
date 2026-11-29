-- Categorias e taxas de referência do protótipo validado (ajustáveis no admin).
INSERT INTO categoria (id, nome, unidade, preco_unidade_centavos, minimo_centavos) VALUES
    ('entulho',    'Retirada de entulho',   'm³',      9000, 12000),
    ('pet',        'Passear com cachorro',  'hora',    3000,  3000),
    ('piso',       'Assentar piso/azulejo', 'm²',      4500, 15000),
    ('jardim',     'Limpeza de jardim',     'm²',       400,  8000),
    ('lampada',    'Troca de lâmpadas',     'unidade', 1500,  4000),
    ('instalacao', 'Pequenas instalações',  'item',    6000,  6000),
    ('limpeza',    'Faxina leve',           'hora',    3500, 10500);

INSERT INTO taxa (comissao_prestador_pct, taxa_contratante_pct) VALUES (12, 5);
