-- Conta a receber: cobrança de um atendimento, vinculada ao paciente e (quando houver) ao
-- agendamento. Nasce PENDENTE ao concluir a consulta ou por lançamento manual; ao registrar o
-- pagamento vira PAID. Isolada por clínica (P-06). Valor em NUMERIC — dinheiro exato, nunca ponto
-- flutuante. UNIQUE em appointment_id garante no máximo uma cobrança por agendamento (idempotência
-- da geração automática); múltiplos NULL são permitidos (lançamentos manuais sem agenda).

CREATE TABLE charge (
    id              UUID PRIMARY KEY,
    clinic_id       UUID           NOT NULL REFERENCES clinic (id),
    patient_id      UUID           NOT NULL REFERENCES patient (id),
    appointment_id  UUID           REFERENCES appointment (id),
    service_type_id UUID           REFERENCES service_type (id),
    description     VARCHAR(200)   NOT NULL,
    amount          NUMERIC(12, 2) NOT NULL,
    status          VARCHAR(16)    NOT NULL,
    payment_method  VARCHAR(20),
    paid_at         TIMESTAMPTZ,
    payer_name      VARCHAR(160),
    payer_document  VARCHAR(20),
    notes           VARCHAR(300),
    created_by      UUID,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT uq_charge_appointment UNIQUE (appointment_id)
);

CREATE INDEX idx_charge_clinic_status ON charge (clinic_id, status);
CREATE INDEX idx_charge_patient ON charge (patient_id);
CREATE INDEX idx_charge_paid_at ON charge (clinic_id, paid_at);
