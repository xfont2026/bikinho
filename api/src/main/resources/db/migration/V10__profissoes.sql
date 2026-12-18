-- Profissões: segundo nível abaixo das categorias. A categoria continua sendo a unidade de preço, de raio e de aviso
-- de bico novo; a profissão diz exatamente o que o prestador faz e o que o contratante procura.
-- Grupo é o título que junta categorias na tela ("Construção e manutenção"); a ordem do grupo é a menor ordem das
-- suas categorias. Tudo editável pelo admin, sem mexer em código.

ALTER TABLE categoria ADD COLUMN grupo varchar(60) NOT NULL DEFAULT 'Outros serviços';

-- Categorias novas para profissões que não cabiam nas atuais. Preços iniciais por hora: o admin ajusta.
INSERT INTO categoria (id, nome, unidade, preco_unidade_centavos, minimo_centavos, exemplos) VALUES
    ('foto-video', 'Foto, vídeo e som',          'hora', 8000, 16000, 'Fotografia e filmagem de evento, DJ, som'),
    ('transporte', 'Motorista e transporte',     'hora', 4500,  9000, 'Motorista particular, levar e buscar pessoas no carro do contratante'),
    ('digital',    'Serviços digitais e criação', 'hora', 7000,  7000, 'Site, sistema, arte, edição de vídeo, redes sociais'),
    ('costura',    'Costura e ajustes',          'hora', 4000,  4000, 'Barra, ajustes, consertos de roupa'),
    ('apoio',      'Apoio, vendas e trabalho temporário', 'hora', 3000, 6000, 'Ajudante geral, repositor, panfletagem, promotor, apoio administrativo')
ON CONFLICT (id) DO NOTHING;

UPDATE categoria c SET grupo = g.grupo, ordem = g.ordem FROM (VALUES
    ('reparos',    'Construção e manutenção', 10), ('eletrica',  'Construção e manutenção', 11),
    ('hidraulica', 'Construção e manutenção', 12), ('pintura',   'Construção e manutenção', 13),
    ('obras',      'Construção e manutenção', 14), ('montagem',  'Construção e manutenção', 15),
    ('limpeza',    'Limpeza e serviços domésticos', 20), ('jardim', 'Limpeza e serviços domésticos', 21),
    ('beleza',     'Beleza e bem-estar', 30),
    ('eventos',    'Eventos e alimentação', 40), ('foto-video', 'Eventos e alimentação', 41),
    ('transporte', 'Transporte e logística', 50), ('recados', 'Transporte e logística', 51),
    ('mudanca',    'Transporte e logística', 52),
    ('tecnologia', 'Tecnologia', 60), ('digital', 'Tecnologia', 61),
    ('pessoas',    'Cuidados pessoais e animais', 70), ('pets', 'Cuidados pessoais e animais', 71),
    ('aulas',      'Educação e outros serviços', 80), ('costura', 'Educação e outros serviços', 81),
    ('apoio',      'Educação e outros serviços', 82), ('outros', 'Educação e outros serviços', 999)
) AS g (id, grupo, ordem) WHERE c.id = g.id;

CREATE TABLE profissao (
    id           varchar(60) PRIMARY KEY,
    nome         varchar(60) NOT NULL,
    categoria_id varchar(40) NOT NULL REFERENCES categoria (id),
    ordem        int         NOT NULL DEFAULT 100,
    ativa        boolean     NOT NULL DEFAULT true
);
CREATE INDEX profissao_categoria_idx ON profissao (categoria_id);

CREATE TABLE prestador_profissao (
    usuario_id   uuid        NOT NULL REFERENCES usuario (id),
    profissao_id varchar(60) NOT NULL REFERENCES profissao (id),
    PRIMARY KEY (usuario_id, profissao_id)
);
CREATE INDEX prestador_profissao_profissao_idx ON prestador_profissao (profissao_id);

-- Opcional: bicos antigos e quem publica sem escolher profissão ficam só com a categoria.
ALTER TABLE bico ADD COLUMN profissao_id varchar(60) REFERENCES profissao (id);

INSERT INTO profissao (id, nome, categoria_id, ordem) VALUES
    -- Construção e manutenção
    ('pedreiro', 'Pedreiro', 'obras', 1),
    ('pintor', 'Pintor', 'pintura', 2),
    ('eletricista', 'Eletricista', 'eletrica', 3),
    ('encanador', 'Encanador', 'hidraulica', 4),
    ('marceneiro', 'Marceneiro', 'reparos', 5),
    ('carpinteiro', 'Carpinteiro', 'reparos', 6),
    ('serralheiro', 'Serralheiro', 'reparos', 7),
    ('vidraceiro', 'Vidraceiro', 'reparos', 8),
    ('gesseiro', 'Gesseiro', 'obras', 9),
    ('telhadista', 'Telhadista', 'obras', 10),
    ('azulejista', 'Azulejista', 'obras', 11),
    ('montador-moveis', 'Montador de móveis', 'montagem', 12),
    ('instalador-ar-condicionado', 'Instalador de ar-condicionado', 'montagem', 13),
    ('tecnico-eletrodomesticos', 'Técnico de eletrodomésticos', 'reparos', 14),
    ('instalador-cameras', 'Instalador de câmeras', 'montagem', 15),
    -- Limpeza e serviços domésticos
    ('diarista', 'Diarista', 'limpeza', 1),
    ('faxineira', 'Faxineira', 'limpeza', 2),
    ('passadeira', 'Passadeira', 'limpeza', 3),
    ('lavadeira', 'Lavadeira', 'limpeza', 4),
    ('jardineiro', 'Jardineiro', 'jardim', 5),
    ('piscineiro', 'Piscineiro', 'jardim', 6),
    ('lavador-carros', 'Lavador de carros', 'limpeza', 7),
    ('higienizador-estofados', 'Higienizador de estofados', 'limpeza', 8),
    ('organizador-residencial', 'Organizador residencial', 'limpeza', 9),
    -- Beleza e bem-estar
    ('cabeleireiro', 'Cabeleireiro', 'beleza', 1),
    ('barbeiro', 'Barbeiro', 'beleza', 2),
    ('manicure', 'Manicure', 'beleza', 3),
    ('pedicure', 'Pedicure', 'beleza', 4),
    ('maquiador', 'Maquiador', 'beleza', 5),
    ('designer-sobrancelhas', 'Designer de sobrancelhas', 'beleza', 6),
    -- Eventos e alimentação
    ('garcom', 'Garçom', 'eventos', 1),
    ('bartender', 'Bartender', 'eventos', 2),
    ('cozinheiro', 'Cozinheiro', 'eventos', 3),
    ('churrasqueiro', 'Churrasqueiro', 'eventos', 4),
    ('confeiteiro', 'Confeiteiro', 'eventos', 5),
    ('fotografo', 'Fotógrafo', 'foto-video', 6),
    ('videomaker', 'Videomaker', 'foto-video', 7),
    ('dj', 'DJ', 'foto-video', 8),
    ('decorador', 'Decorador', 'eventos', 9),
    ('auxiliar-eventos', 'Auxiliar de eventos', 'eventos', 10),
    ('recreador', 'Recreador', 'eventos', 11),
    -- Transporte e logística
    ('motorista', 'Motorista', 'transporte', 1),
    ('motoboy', 'Motoboy', 'recados', 2),
    ('entregador', 'Entregador', 'recados', 3),
    ('ajudante-mudanca', 'Ajudante de mudança', 'mudanca', 4),
    ('carreteiro', 'Carreteiro', 'mudanca', 5),
    ('auxiliar-carga-descarga', 'Auxiliar de carga e descarga', 'mudanca', 6),
    -- Tecnologia
    ('tecnico-informatica', 'Técnico de informática', 'tecnologia', 1),
    ('tecnico-celulares', 'Técnico de celulares', 'tecnologia', 2),
    ('instalador-redes', 'Instalador de redes', 'tecnologia', 3),
    ('desenvolvedor', 'Desenvolvedor', 'digital', 4),
    ('designer-grafico', 'Designer gráfico', 'digital', 5),
    ('editor-videos', 'Editor de vídeos', 'digital', 6),
    ('gestor-redes-sociais', 'Gestor de redes sociais', 'digital', 7),
    -- Cuidados pessoais e animais
    ('baba', 'Babá', 'pessoas', 1),
    ('cuidador-idosos', 'Cuidador de idosos', 'pessoas', 2),
    ('passeador-caes', 'Passeador de cães', 'pets', 3),
    ('pet-sitter', 'Pet sitter', 'pets', 4),
    ('banhista-tosador', 'Banhista e tosador', 'pets', 5),
    -- Educação e outros serviços
    ('professor-particular', 'Professor particular', 'aulas', 1),
    ('instrutor-idiomas', 'Instrutor de idiomas', 'aulas', 2),
    ('professor-musica', 'Professor de música', 'aulas', 3),
    ('costureira', 'Costureira', 'costura', 4),
    ('auxiliar-administrativo', 'Auxiliar administrativo', 'apoio', 5),
    ('promotor-vendas', 'Promotor de vendas', 'apoio', 6),
    ('panfleteiro', 'Panfleteiro', 'apoio', 7),
    ('repositor', 'Repositor', 'apoio', 8),
    ('ajudante-geral', 'Ajudante geral', 'apoio', 9);
