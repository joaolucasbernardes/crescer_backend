-- Agendamento ganha modalidade (presencial ou telemedicina) e o médico responsável pela consulta.
-- O profissional só é obrigatório na telemedicina (validado na aplicação); presencial pode ser nulo.

ALTER TABLE appointment
    ADD COLUMN modality        VARCHAR(16) NOT NULL DEFAULT 'IN_PERSON',
    ADD COLUMN professional_id UUID REFERENCES app_user (id);

-- Agendamentos já existentes são presenciais; o default 'IN_PERSON' os classifica corretamente.
-- Daqui em diante a modalidade é sempre explícita no insert, então o default deixa de ser necessário.
ALTER TABLE appointment ALTER COLUMN modality DROP DEFAULT;

CREATE INDEX idx_appointment_professional ON appointment (professional_id);
