-- MFA (TOTP) por usuário. Obrigatório para perfis clínicos (RN-19).
-- O segredo é o material da chave TOTP em Base32; protegido pela criptografia
-- em repouso do banco. Criptografia em nível de aplicação fica como endurecimento
-- futuro quando o cofre de chaves estiver disponível (A04).
ALTER TABLE app_user
    ADD COLUMN mfa_secret  VARCHAR(64),
    ADD COLUMN mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE;
