-- Anexos clínicos de um paciente (exames, laudos, imagens). O arquivo em si fica no storage
-- S3-compatível (fora da raiz web); aqui guardamos apenas os metadados e a chave de objeto. Quem
-- enviou é registrado para auditoria. Isolado por clínica (P-06).

CREATE TABLE attachment (
    id            UUID PRIMARY KEY,
    clinic_id     UUID         NOT NULL REFERENCES clinic (id),
    patient_id    UUID         NOT NULL REFERENCES patient (id),
    file_name     VARCHAR(255) NOT NULL,
    content_type  VARCHAR(120) NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    storage_key   VARCHAR(255) NOT NULL UNIQUE,
    uploaded_by   UUID         NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_attachment_clinic ON attachment (clinic_id);
CREATE INDEX idx_attachment_patient ON attachment (patient_id, created_at);
