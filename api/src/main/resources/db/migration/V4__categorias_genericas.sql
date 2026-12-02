-- Categorias amplas, todas cobradas por hora estimada, para caber qualquer serviço.
-- "exemplos" ajuda quem publica a achar a categoria; "Outros serviços" fica por último (ordem).
ALTER TABLE categoria ADD COLUMN exemplos varchar(160);
ALTER TABLE categoria ADD COLUMN ordem int NOT NULL DEFAULT 100;

INSERT INTO categoria (id, nome, unidade, preco_unidade_centavos, minimo_centavos, exemplos) VALUES
    ('limpeza',    'Limpeza e faxina',              'hora', 3500,  7000, 'Faxina, limpeza pós-obra, passar roupa, organizar armários'),
    ('reparos',    'Reparos e manutenção',          'hora', 5000,  8000, 'Consertos em geral, portas, fechaduras, vedação, marido de aluguel'),
    ('eletrica',   'Elétrica',                      'hora', 6000,  9000, 'Tomadas, chuveiro, lâmpadas, luminárias, disjuntor'),
    ('hidraulica', 'Hidráulica',                    'hora', 6000,  9000, 'Torneira, vazamento, descarga, desentupir pia'),
    ('pintura',    'Pintura',                       'hora', 4500,  9000, 'Paredes, portões, grades, retoques'),
    ('obras',      'Pequenas obras e reformas',     'hora', 5000, 15000, 'Assentar piso e azulejo, reboco, alvenaria, gesso'),
    ('montagem',   'Montagem e instalação',         'hora', 5000,  6000, 'Montar móveis, instalar TV, suportes, prateleiras, cortinas'),
    ('jardim',     'Jardim e quintal',              'hora', 3500,  7000, 'Cortar grama, poda, limpeza de quintal e terreno'),
    ('mudanca',    'Mudança, carreto e entulho',    'hora', 5000, 10000, 'Carregar e levar coisas, mudança pequena, retirar entulho'),
    ('pets',       'Cuidado com pets',              'hora', 3000,  3000, 'Passear com cachorro, visitar e alimentar, banho'),
    ('pessoas',    'Cuidado com pessoas',           'hora', 3500,  7000, 'Acompanhar idoso, olhar criança, acompanhar em consulta'),
    ('aulas',      'Aulas e reforço',               'hora', 5000,  5000, 'Reforço escolar, idiomas, música, informática básica'),
    ('tecnologia', 'Informática e celular',         'hora', 6000,  6000, 'Configurar computador, celular, impressora, Wi-Fi'),
    ('beleza',     'Beleza e bem-estar',            'hora', 5000,  5000, 'Cabelo, unha, maquiagem, massagem em domicílio'),
    ('eventos',    'Festas e eventos',              'hora', 3500, 10500, 'Garçom, ajudante de cozinha, montar e desmontar festa'),
    ('recados',    'Entregas e recados',            'hora', 3000,  3000, 'Levar ou buscar algo, fila, compras, pequenos recados')
ON CONFLICT (id) DO UPDATE SET nome = EXCLUDED.nome, unidade = EXCLUDED.unidade,
    preco_unidade_centavos = EXCLUDED.preco_unidade_centavos, minimo_centavos = EXCLUDED.minimo_centavos,
    exemplos = EXCLUDED.exemplos, ativa = true;

INSERT INTO categoria (id, nome, unidade, preco_unidade_centavos, minimo_centavos, exemplos, ordem) VALUES
    ('outros', 'Outros serviços', 'hora', 4000, 4000, 'Não achou a categoria? Descreva o serviço que alguém perto faz', 999);

-- As categorias antigas viram as amplas equivalentes (bicos e habilidades já cadastrados).
CREATE TEMP TABLE de_para (de varchar(40), para varchar(40)) ON COMMIT DROP;
INSERT INTO de_para VALUES ('entulho', 'mudanca'), ('pet', 'pets'), ('piso', 'obras'), ('lampada', 'eletrica'), ('instalacao', 'montagem');

UPDATE bico b SET categoria_id = d.para FROM de_para d WHERE b.categoria_id = d.de;
INSERT INTO prestador_habilidade (usuario_id, categoria_id)
    SELECT h.usuario_id, d.para FROM prestador_habilidade h JOIN de_para d ON h.categoria_id = d.de
    ON CONFLICT DO NOTHING;
DELETE FROM prestador_habilidade WHERE categoria_id IN (SELECT de FROM de_para);
DELETE FROM categoria WHERE id IN (SELECT de FROM de_para);
