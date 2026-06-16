-- Log de auditoria imutável (P-03, RN-04, A08). Cada entrada encadeia o hash da anterior
-- (prev_hash -> entry_hash), tornando adulteração detectável: alterar uma linha quebra a cadeia.

CREATE TABLE audit_log (
    id            UUID PRIMARY KEY,
    seq           BIGINT GENERATED ALWAYS AS IDENTITY,
    occurred_at   TIMESTAMPTZ  NOT NULL,
    actor_user_id UUID,
    actor_email   VARCHAR(255),
    clinic_id     UUID,
    action        VARCHAR(120) NOT NULL,
    http_method   VARCHAR(10),
    path          VARCHAR(512),
    status_code   INTEGER,
    ip            VARCHAR(45),
    prev_hash     VARCHAR(64),
    entry_hash    VARCHAR(64)  NOT NULL
);

-- seq dá ordem total para o encadeamento; os índices servem às consultas de auditoria por tenant/ator.
CREATE INDEX idx_audit_log_seq ON audit_log (seq DESC);
CREATE INDEX idx_audit_log_clinic ON audit_log (clinic_id, occurred_at);
CREATE INDEX idx_audit_log_actor ON audit_log (actor_user_id, occurred_at);

-- Somente-anexação imposto no banco: nenhuma origem (nem a aplicação) pode alterar ou apagar.
CREATE FUNCTION audit_log_block_mutation() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'audit_log é imutável: operação % bloqueada', TG_OP;
END;
$$;

CREATE TRIGGER trg_audit_log_block_mutation
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_block_mutation();
