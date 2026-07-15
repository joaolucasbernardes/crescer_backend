-- Inscrição de Web Push do responsável (lembretes no celular). Cada navegador/dispositivo gera um
-- endpoint único no serviço de push do fabricante; as chaves p256dh/auth cifram o conteúdo de ponta
-- a ponta (RFC 8291) — o serviço de push não consegue ler a mensagem. Sem vínculo com clínica: o
-- dado é do responsável, como a guardian_account.

CREATE TABLE push_subscription (
    id          UUID PRIMARY KEY,
    guardian_id UUID          NOT NULL REFERENCES guardian (id),
    endpoint    VARCHAR(2048) NOT NULL,
    p256dh      VARCHAR(128)  NOT NULL,
    auth        VARCHAR(64)   NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_push_subscription_endpoint UNIQUE (endpoint)
);

CREATE INDEX idx_push_subscription_guardian ON push_subscription (guardian_id);
