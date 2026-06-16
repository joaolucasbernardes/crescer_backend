-- Vínculo entre responsável e criança, com registro de consentimento LGPD (RN-14): data e versão
-- do termo aceito. Sem este vínculo + consentimento não há, futuramente, acesso da família.
-- Isolado por clínica (P-06); um responsável só pode vincular-se uma vez a cada criança.

CREATE TABLE guardian_patient_link (
    id                   UUID PRIMARY KEY,
    clinic_id            UUID        NOT NULL REFERENCES clinic (id),
    guardian_id          UUID        NOT NULL REFERENCES guardian (id),
    patient_id           UUID        NOT NULL REFERENCES patient (id),
    relationship         VARCHAR(20) NOT NULL,
    consent_term_version VARCHAR(40) NOT NULL,
    consent_granted_at   TIMESTAMPTZ NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_guardian_patient UNIQUE (guardian_id, patient_id)
);

CREATE INDEX idx_gpl_clinic ON guardian_patient_link (clinic_id);
CREATE INDEX idx_gpl_patient ON guardian_patient_link (patient_id);
CREATE INDEX idx_gpl_guardian ON guardian_patient_link (guardian_id);
