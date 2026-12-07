-- LGPD: qual versão dos termos a pessoa aceitou e quando a conta foi excluída (anonimizada).
ALTER TABLE usuario ADD COLUMN termos_versao varchar(20);
ALTER TABLE usuario ADD COLUMN excluido_em timestamptz;
UPDATE usuario SET termos_versao = 'pre-lancamento' WHERE consentimento_em IS NOT NULL;
