-- Prescrição médica de um paciente: ato exclusivo do médico (RN-03). Uma prescrição agrupa um ou
-- mais itens (medicamento, posologia, via, frequência, duração). É um registro clínico — criado e
-- consultado, não editado. Isolada por clínica (P-06).

CREATE TABLE prescription (
    id            UUID PRIMARY KEY,
    clinic_id     UUID        NOT NULL REFERENCES clinic (id),
    patient_id    UUID        NOT NULL REFERENCES patient (id),
    notes         TEXT,
    prescribed_by UUID        NOT NULL REFERENCES app_user (id),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_prescription_clinic ON prescription (clinic_id);
CREATE INDEX idx_prescription_patient ON prescription (patient_id, created_at);

CREATE TABLE prescription_item (
    id              UUID PRIMARY KEY,
    clinic_id       UUID         NOT NULL REFERENCES clinic (id),
    prescription_id UUID         NOT NULL REFERENCES prescription (id) ON DELETE CASCADE,
    medication_name VARCHAR(160) NOT NULL,
    dosage          VARCHAR(120) NOT NULL,
    route           VARCHAR(24)  NOT NULL,
    frequency       VARCHAR(120) NOT NULL,
    duration_days   INTEGER,
    instructions    VARCHAR(500),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_prescription_item_clinic ON prescription_item (clinic_id);
CREATE INDEX idx_prescription_item_prescription ON prescription_item (prescription_id);
