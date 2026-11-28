-- =====================================================================
-- Etapas 2 a 9 - Parcelas, Ficha de Adesão e cobrança automática
-- Rode UMA vez no banco emprestimos_motoristas (pgAdmin / DBeaver / IntelliJ),
-- de preferência ANTES de subir a nova versão do sistema.
--
-- O que ele faz:
--  1) Remove as travas (CHECK) que o Hibernate criou nas colunas "status".
--     Elas só aceitam os valores antigos e recusariam o novo status VENCIDO.
-- As tabelas e colunas novas (parcelas, fichas_adesao, rg_cnh, etc.)
-- são criadas automaticamente pelo sistema ao subir (ddl-auto=update).
-- Empréstimos antigos continuam funcionando no "modo legado" (sem parcelas).
-- =====================================================================

BEGIN;

DO $$
DECLARE
    r RECORD;
BEGIN
    FOR r IN
        SELECT c.conrelid::regclass AS tabela, c.conname AS nome
          FROM pg_constraint c
          JOIN pg_class t ON t.oid = c.conrelid
         WHERE c.contype = 'c'
           AND t.relname IN ('emprestimos', 'pagamentos', 'parcelas', 'fichas_adesao')
           AND pg_get_constraintdef(c.oid) ILIKE '%status%'
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', r.tabela, r.nome);
        RAISE NOTICE 'Removida trava % da tabela %', r.nome, r.tabela;
    END LOOP;
END $$;

COMMIT;
