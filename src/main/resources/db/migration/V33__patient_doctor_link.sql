-- Vínculo entre criança e médico responsável. Um paciente pode ter mais de um médico (ex.:
-- ortopedista + neuropediatra) e só é atendido/agendado por quem está vinculado. Isolado por
-- clínica (P-06); um médico só se vincula uma vez a cada criança.

CREATE TABLE patient_doctor_link (
    id          UUID PRIMARY KEY,
    clinic_id   UUID        NOT NULL REFERENCES clinic (id),
    patient_id  UUID        NOT NULL REFERENCES patient (id),
    doctor_id   UUID        NOT NULL REFERENCES app_user (id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    assigned_by UUID,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_patient_doctor UNIQUE (patient_id, doctor_id)
);

CREATE INDEX idx_pdl_clinic ON patient_doctor_link (clinic_id);
CREATE INDEX idx_pdl_patient ON patient_doctor_link (patient_id);
CREATE INDEX idx_pdl_doctor ON patient_doctor_link (doctor_id);

-- Backfill: vincula cada paciente existente a cada médico (papel MEDICO) da sua própria clínica.
-- Sem isso, ao passar a filtrar a lista por médico, os pacientes já cadastrados sumiriam das telas.
INSERT INTO patient_doctor_link (id, clinic_id, patient_id, doctor_id, assigned_at)
SELECT gen_random_uuid(), p.clinic_id, p.id, u.id, now()
FROM patient p
JOIN app_user u ON u.clinic_id = p.clinic_id
JOIN app_user_role r ON r.user_id = u.id AND r.role = 'MEDICO';
