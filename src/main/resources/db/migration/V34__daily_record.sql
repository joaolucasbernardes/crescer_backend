-- Diário registrado em casa pelo responsável (RN-15): peso, febre, sintomas, sono, alimentação,
-- fraldas ou uma anotação livre. Entra no prontuário como "informado pelo responsável" e assim
-- permanece até o médico revisar (reviewed_*). O registro em si é imutável — a revisão só o
-- carimba. Isolado por clínica (P-06); a autoria é sempre de um responsável vinculado.

CREATE TABLE daily_record (
    id           UUID PRIMARY KEY,
    clinic_id    UUID          NOT NULL REFERENCES clinic (id),
    patient_id   UUID          NOT NULL REFERENCES patient (id),
    guardian_id  UUID          NOT NULL REFERENCES guardian (id),
    type         VARCHAR(20)   NOT NULL,
    value        NUMERIC(6, 2),
    note         VARCHAR(500),
    recorded_at  TIMESTAMPTZ   NOT NULL,
    reviewed_at  TIMESTAMPTZ,
    reviewed_by  UUID          REFERENCES app_user (id),
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_daily_record_type CHECK
        (type IN ('WEIGHT', 'FEVER', 'SYMPTOM', 'SLEEP', 'FEEDING', 'DIAPER', 'NOTE'))
);

CREATE INDEX idx_daily_record_patient ON daily_record (patient_id, recorded_at DESC);
