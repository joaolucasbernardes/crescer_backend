-- Tabela de preços da clínica: cada tipo de atendimento/procedimento com seu valor. Isolada por
-- clínica (P-06). Não se exclui — desativar preserva o histórico das cobranças que a referenciam.

CREATE TABLE service_type (
    id          UUID PRIMARY KEY,
    clinic_id   UUID          NOT NULL REFERENCES clinic (id),
    name        VARCHAR(120)  NOT NULL,
    description VARCHAR(300),
    price       NUMERIC(12, 2) NOT NULL,
    kind        VARCHAR(20)   NOT NULL,
    active      BOOLEAN       NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_service_type_clinic ON service_type (clinic_id, name);
