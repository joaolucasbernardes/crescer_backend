-- Triagem pré-consulta preenchida pelo responsável (RN-15): motivo + questionário curto que
-- pré-preenche a consulta para o médico. Uma por agendamento; o responsável pode revisá-la até o
-- horário da consulta (upsert). Isolada por clínica (P-06).

CREATE TABLE appointment_triage (
    id               UUID PRIMARY KEY,
    clinic_id        UUID         NOT NULL REFERENCES clinic (id),
    appointment_id   UUID         NOT NULL UNIQUE REFERENCES appointment (id),
    guardian_id      UUID         NOT NULL REFERENCES guardian (id),
    main_complaint   VARCHAR(300) NOT NULL,
    symptoms         VARCHAR(500),
    started_days_ago INTEGER,
    medications      VARCHAR(300),
    questions        VARCHAR(500),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
