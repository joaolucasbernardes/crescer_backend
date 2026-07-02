-- Sessão de teleconsulta, ligada 1:1 a um agendamento de telemedicina (Fase 5, claude.md §8).
-- A sala só "abre" quando o médico entra (status LIVE); antes disso o responsável aguarda numa tela
-- prévia. O room_name é opaco e a autorização é por consulta + vínculo (P-06). O TCLE (consentimento
-- da teleconsulta) é registrado por sessão, antes do primeiro acesso do responsável (LGPD/§8).

CREATE TABLE telemedicine_session (
    id                       UUID PRIMARY KEY,
    clinic_id                UUID         NOT NULL REFERENCES clinic (id),
    appointment_id           UUID         NOT NULL UNIQUE REFERENCES appointment (id),
    room_name                VARCHAR(64)  NOT NULL UNIQUE,
    status                   VARCHAR(16)  NOT NULL,
    host_user_id             UUID         REFERENCES app_user (id),
    started_at               TIMESTAMPTZ,
    doctor_joined_at         TIMESTAMPTZ,
    guardian_joined_at       TIMESTAMPTZ,
    ended_at                 TIMESTAMPTZ,
    guardian_consent_version VARCHAR(40),
    guardian_consent_at      TIMESTAMPTZ,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_telemedicine_clinic ON telemedicine_session (clinic_id, status);
