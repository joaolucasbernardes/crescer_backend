-- Consulta: encontro clínico (puericultura ou consulta aguda). Compõe o prontuário longitudinal
-- da criança (RN-01). Isolada por clínica (P-06).

CREATE TABLE consultation (
    id              UUID PRIMARY KEY,
    clinic_id       UUID        NOT NULL REFERENCES clinic (id),
    patient_id      UUID        NOT NULL REFERENCES patient (id),
    type            VARCHAR(20) NOT NULL,
    occurred_at     TIMESTAMPTZ NOT NULL,
    chief_complaint VARCHAR(500),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_consultation_clinic ON consultation (clinic_id);
-- A linha do tempo do paciente é lida por data; o índice serve a essa ordenação.
CREATE INDEX idx_consultation_patient ON consultation (patient_id, occurred_at);
