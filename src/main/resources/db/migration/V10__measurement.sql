-- Medidas antropométricas (peso/estatura/perímetro cefálico) vinculadas à idade exata da criança
-- (RN-06). z-score/percentil/classificação são calculados na curva da OMS e podem ser nulos quando
-- não há referência para a idade. Origem distingue medido no consultório do informado pela família
-- (RN-15). Isolada por clínica (P-06).

CREATE TABLE measurement (
    id             UUID PRIMARY KEY,
    clinic_id      UUID         NOT NULL REFERENCES clinic (id),
    patient_id     UUID         NOT NULL REFERENCES patient (id),
    type           VARCHAR(24)  NOT NULL,
    value          NUMERIC(7, 3) NOT NULL,
    measured_on    DATE         NOT NULL,
    age_days       INTEGER      NOT NULL,
    z_score        DOUBLE PRECISION,
    percentile     DOUBLE PRECISION,
    classification VARCHAR(20),
    origin         VARCHAR(24)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_measurement_clinic ON measurement (clinic_id);
-- A curva é lida por tipo de medida ao longo do tempo; o índice serve a essa série.
CREATE INDEX idx_measurement_patient ON measurement (patient_id, type, measured_on);
