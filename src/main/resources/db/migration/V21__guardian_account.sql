-- Credencial de acesso do responsável ao app da família. Conta separada do app_user (perfis
-- clínicos): o responsável autentica por vínculo (RN-14), sem o MFA de perfil clínico. Um
-- responsável (guardian) tem no máximo uma conta; o e-mail é a identidade global de login.

CREATE TABLE guardian_account (
    id            UUID PRIMARY KEY,
    guardian_id   UUID         NOT NULL REFERENCES guardian (id),
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_guardian_account_email UNIQUE (email),
    CONSTRAINT uq_guardian_account_guardian UNIQUE (guardian_id)
);
