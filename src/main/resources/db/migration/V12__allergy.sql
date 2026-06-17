-- Alergias da criança. Sempre visíveis e usadas para alertar ao prescrever (RN-12/13).
-- Isolada por clínica (P-06).

CREATE TABLE allergy (
    id          UUID PRIMARY KEY,
    clinic_id   UUID         NOT NULL REFERENCES clinic (id),
    patient_id  UUID         NOT NULL REFERENCES patient (id),
    substance   VARCHAR(160) NOT NULL,
    reaction    VARCHAR(500),
    severity    VARCHAR(20)  NOT NULL,
    recorded_on DATE         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_allergy_clinic ON allergy (clinic_id);
CREATE INDEX idx_allergy_patient ON allergy (patient_id);
