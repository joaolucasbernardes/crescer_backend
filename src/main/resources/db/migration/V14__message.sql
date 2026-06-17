-- Mensagens seguras vinculadas ao prontuário da criança (RN-16). Por ora só a equipe da clínica
-- escreve; o lado da família entra quando o app for liberado (Fase 3). Isolada por clínica (P-06).

CREATE TABLE message (
    id         UUID PRIMARY KEY,
    clinic_id  UUID         NOT NULL REFERENCES clinic (id),
    patient_id UUID         NOT NULL REFERENCES patient (id),
    author_id  UUID         NOT NULL REFERENCES app_user (id),
    content    TEXT         NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_message_clinic ON message (clinic_id);
CREATE INDEX idx_message_patient ON message (patient_id, created_at);
