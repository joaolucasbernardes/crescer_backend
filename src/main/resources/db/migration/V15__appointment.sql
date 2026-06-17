-- Agendamentos (agenda da clínica). Permite confirmar, remarcar e cancelar. Isolado por
-- clínica (P-06).

CREATE TABLE appointment (
    id           UUID PRIMARY KEY,
    clinic_id    UUID         NOT NULL REFERENCES clinic (id),
    patient_id   UUID         NOT NULL REFERENCES patient (id),
    scheduled_at TIMESTAMPTZ  NOT NULL,
    reason       VARCHAR(300),
    status       VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_appointment_clinic ON appointment (clinic_id, scheduled_at);
CREATE INDEX idx_appointment_patient ON appointment (patient_id, scheduled_at);
