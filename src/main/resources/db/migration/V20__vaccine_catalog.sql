-- Catálogo de vacinas da clínica (cadastro): a lista controlada que alimenta o autocomplete do
-- registro de dose. Isolado por clínica (P-06). O código casa com o calendário PNI para a situação
-- vacinal; nome e fabricante facilitam o preenchimento. Semeado pelo VaccineCatalogSeeder (dev).

CREATE TABLE vaccine_catalog (
    id           UUID PRIMARY KEY,
    clinic_id    UUID         NOT NULL REFERENCES clinic (id),
    code         VARCHAR(40)  NOT NULL,
    name         VARCHAR(120) NOT NULL,
    manufacturer VARCHAR(120),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_vaccine_catalog_code UNIQUE (clinic_id, code)
);

CREATE INDEX idx_vaccine_catalog_clinic ON vaccine_catalog (clinic_id);
