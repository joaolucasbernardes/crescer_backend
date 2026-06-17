-- Dose de vacina aplicada na criança. Cada registro guarda lote, fabricante e aplicador (RN-10),
-- essenciais para rastreabilidade. Isolada por clínica (P-06). Uma mesma dose de uma vacina é
-- registrada uma única vez por paciente.

CREATE TABLE applied_vaccine (
    id           UUID PRIMARY KEY,
    clinic_id    UUID         NOT NULL REFERENCES clinic (id),
    patient_id   UUID         NOT NULL REFERENCES patient (id),
    vaccine_code VARCHAR(40)  NOT NULL,
    dose_number  INTEGER      NOT NULL,
    applied_on   DATE         NOT NULL,
    lot          VARCHAR(60),
    manufacturer VARCHAR(120),
    applicator   VARCHAR(160),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_applied_vaccine UNIQUE (patient_id, vaccine_code, dose_number)
);

CREATE INDEX idx_applied_vaccine_clinic ON applied_vaccine (clinic_id);
CREATE INDEX idx_applied_vaccine_patient ON applied_vaccine (patient_id);
