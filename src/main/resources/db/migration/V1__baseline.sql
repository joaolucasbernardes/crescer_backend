-- Baseline do schema. As tabelas de domínio chegam nas próximas migrations.
-- pgcrypto habilita gen_random_uuid(), usado como chave primária das entidades clínicas.
CREATE EXTENSION IF NOT EXISTS pgcrypto;
