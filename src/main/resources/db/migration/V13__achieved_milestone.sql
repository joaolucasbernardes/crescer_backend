-- Marcos do desenvolvimento atingidos pela criança. A situação (atingido / no esperado / atenção)
-- é calculada contra o catálogo de referência. Isolada por clínica (P-06). Um marco é registrado
-- uma única vez por paciente.

CREATE TABLE achieved_milestone (
    id             UUID PRIMARY KEY,
    clinic_id      UUID        NOT NULL REFERENCES clinic (id),
    patient_id     UUID        NOT NULL REFERENCES patient (id),
    milestone_code VARCHAR(40) NOT NULL,
    achieved_on    DATE        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_achieved_milestone UNIQUE (patient_id, milestone_code)
);

CREATE INDEX idx_achieved_milestone_clinic ON achieved_milestone (clinic_id);
CREATE INDEX idx_achieved_milestone_patient ON achieved_milestone (patient_id);
