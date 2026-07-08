-- Recibo fiscal emitido no pagamento de uma cobrança. Numerado sequencialmente por clínica pelo
-- receipt_counter (incrementado sob trava na mesma transação do pagamento). Os campos são snapshots
-- imutáveis: se a clínica editar seus dados depois, o recibo não muda (P-05). Estorno anula
-- (voided_at), nunca apaga (auditoria).

CREATE TABLE receipt (
    id                  UUID PRIMARY KEY,
    clinic_id           UUID           NOT NULL REFERENCES clinic (id),
    charge_id           UUID           NOT NULL REFERENCES charge (id),
    number              BIGINT         NOT NULL,
    issued_at           TIMESTAMPTZ    NOT NULL,
    amount              NUMERIC(12, 2) NOT NULL,
    description         VARCHAR(200)   NOT NULL,
    patient_name        VARCHAR(160)   NOT NULL,
    payer_name          VARCHAR(160),
    payer_document      VARCHAR(20),
    payment_method      VARCHAR(20),
    clinic_name         VARCHAR(160)   NOT NULL,
    clinic_cnpj         VARCHAR(18),
    clinic_address      VARCHAR(300),
    clinic_phone        VARCHAR(20),
    issuer_name         VARCHAR(160),
    issuer_registration VARCHAR(60),
    issued_by           UUID,
    voided_at           TIMESTAMPTZ,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_receipt_charge UNIQUE (charge_id),
    CONSTRAINT uq_receipt_number UNIQUE (clinic_id, number)
);

CREATE INDEX idx_receipt_clinic ON receipt (clinic_id, number);

-- Contador sequencial por clínica. Uma linha por clínica, incrementada sob trava (P-06).
CREATE TABLE receipt_counter (
    clinic_id   UUID PRIMARY KEY REFERENCES clinic (id),
    last_number BIGINT NOT NULL DEFAULT 0
);

-- Clínicas existentes começam do zero; novas ganham a linha na primeira emissão.
INSERT INTO receipt_counter (clinic_id, last_number)
SELECT id, 0 FROM clinic;
