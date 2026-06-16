-- Responsável legal pela criança, isolado por clínica (P-06). Dados mínimos (LGPD): nome e
-- contato; CPF opcional (identificação). É quem, no futuro, terá acesso ao app da família.

CREATE TABLE guardian (
    id         UUID PRIMARY KEY,
    clinic_id  UUID         NOT NULL REFERENCES clinic (id),
    full_name  VARCHAR(160) NOT NULL,
    cpf        VARCHAR(11),
    email      VARCHAR(255),
    phone      VARCHAR(20),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_guardian_clinic ON guardian (clinic_id);
