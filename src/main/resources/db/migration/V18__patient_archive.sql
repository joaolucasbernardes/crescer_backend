-- Arquivamento (soft delete) de paciente. Prontuário de criança tem guarda mínima obrigatória por
-- lei (CFM/LGPD), então não se apaga o registro: ele é inativado e some da operação do dia a dia,
-- mas permanece retido. Apenas o ADMIN arquiva/restaura, e a ação fica registrada na auditoria.
ALTER TABLE patient
    ADD COLUMN archived_at     TIMESTAMPTZ,
    ADD COLUMN archived_by     UUID REFERENCES app_user (id),
    ADD COLUMN archived_reason VARCHAR(500);

-- As listagens do dia a dia trazem só ativos; este índice parcial serve a essa filtragem.
CREATE INDEX idx_patient_active ON patient (clinic_id) WHERE archived_at IS NULL;
