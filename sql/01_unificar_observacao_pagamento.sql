-- Etapa 1.4 - Unifica as colunas de observação da tabela pagamentos
-- Rode UMA vez no banco emprestimos_motoristas (pgAdmin / DBeaver / IntelliJ).

BEGIN;

-- Copia o que estava em "observacoes" para "observacao" (sem sobrescrever o que já existe)
UPDATE pagamentos
   SET observacao = observacoes
 WHERE observacao IS NULL
   AND observacoes IS NOT NULL;

-- Remove a coluna duplicada
ALTER TABLE pagamentos DROP COLUMN IF EXISTS observacoes;

COMMIT;
