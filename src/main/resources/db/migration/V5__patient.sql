-- Paciente pediátrico (criança). Entidade clínica central, isolada por clínica (P-06).
-- Campos mínimos (LGPD, minimização): nome, nascimento e sexo biológico — este último necessário
-- para as curvas de crescimento da OMS (curvas distintas por sexo).

CREATE TABLE patient (
    id         UUID PRIMARY KEY,
    clinic_id  UUID         NOT NULL REFERENCES clinic (id),
    full_name  VARCHAR(160) NOT NULL,
    birth_date DATE         NOT NULL,
    sex        VARCHAR(10)  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Toda consulta é escopada por clínica; o índice serve a essa filtragem obrigatória.
CREATE INDEX idx_patient_clinic ON patient (clinic_id);
