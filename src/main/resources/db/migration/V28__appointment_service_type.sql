-- O agendamento passa a registrar o tipo de atendimento (tabela de preços): calcula o valor da
-- consulta e alimenta a cobrança gerada ao concluir. Opcional e retrocompatível — consultas
-- antigas ficam sem serviço.

ALTER TABLE appointment
    ADD COLUMN service_type_id UUID REFERENCES service_type (id);

CREATE INDEX idx_appointment_service_type ON appointment (service_type_id);
