-- Mensagens seguras agora são bidirecionais (RN-16): além da equipe da clínica, o responsável
-- também escreve pelo app da família. O autor de cada mensagem é um usuário da equipe (author_id)
-- OU um responsável (guardian_author_id) — nunca os dois, garantido por CHECK. Os recibos de
-- leitura por lado alimentam o indicador de "não lidas" em cada app.

ALTER TABLE message
    ADD COLUMN sender_kind         VARCHAR(16)  NOT NULL DEFAULT 'CLINIC',
    ADD COLUMN guardian_author_id  UUID         REFERENCES guardian (id),
    ADD COLUMN read_by_clinic_at   TIMESTAMPTZ,
    ADD COLUMN read_by_guardian_at TIMESTAMPTZ;

-- Autor da equipe deixa de ser obrigatório: uma mensagem pode vir do responsável.
ALTER TABLE message ALTER COLUMN author_id DROP NOT NULL;

-- Exatamente um autor conforme a origem (equipe = author_id; responsável = guardian_author_id).
ALTER TABLE message ADD CONSTRAINT chk_message_author CHECK (
       (sender_kind = 'CLINIC'   AND author_id IS NOT NULL AND guardian_author_id IS NULL)
    OR (sender_kind = 'GUARDIAN' AND guardian_author_id IS NOT NULL AND author_id IS NULL)
);

-- Índices parciais para o cálculo de não lidas por lado: só as mensagens ainda não lidas.
CREATE INDEX idx_message_unread_guardian ON message (patient_id)
    WHERE sender_kind = 'CLINIC' AND read_by_guardian_at IS NULL;
CREATE INDEX idx_message_unread_clinic ON message (patient_id)
    WHERE sender_kind = 'GUARDIAN' AND read_by_clinic_at IS NULL;

-- As linhas já existentes eram todas da equipe; o default 'CLINIC' as classificou corretamente.
-- Daqui em diante a origem é sempre explícita no insert, então o default deixa de ser necessário.
ALTER TABLE message ALTER COLUMN sender_kind DROP DEFAULT;
