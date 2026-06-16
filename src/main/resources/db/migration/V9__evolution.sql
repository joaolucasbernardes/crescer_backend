-- Evolução clínica: o conteúdo do prontuário escrito na consulta. Enquanto rascunho pode ser
-- editada; uma vez ASSINADA, torna-se imutável (RN-01/02) e correções viram adendos datados.
-- Só o médico assina (RN-03). Isolada por clínica (P-06).

CREATE TABLE evolution (
    id              UUID PRIMARY KEY,
    clinic_id       UUID        NOT NULL REFERENCES clinic (id),
    consultation_id UUID        NOT NULL REFERENCES consultation (id),
    content         TEXT        NOT NULL,
    signed          BOOLEAN     NOT NULL DEFAULT FALSE,
    signed_by       UUID        REFERENCES app_user (id),
    signed_at       TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_evolution_clinic ON evolution (clinic_id);
CREATE INDEX idx_evolution_consultation ON evolution (consultation_id);

CREATE TABLE evolution_addendum (
    id           UUID PRIMARY KEY,
    clinic_id    UUID        NOT NULL REFERENCES clinic (id),
    evolution_id UUID        NOT NULL REFERENCES evolution (id),
    content      TEXT        NOT NULL,
    authored_by  UUID        NOT NULL REFERENCES app_user (id),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_addendum_clinic ON evolution_addendum (clinic_id);
CREATE INDEX idx_addendum_evolution ON evolution_addendum (evolution_id);

-- Imutabilidade no banco (RN-01/02): assinar é o UPDATE de signed=false->true (permitido, pois
-- OLD.signed é false); a partir daí, qualquer UPDATE/DELETE da evolução assinada é bloqueado.
CREATE FUNCTION evolution_block_signed_mutation() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.signed THEN
        RAISE EXCEPTION 'Evolução assinada é imutável: operação % bloqueada', TG_OP;
    END IF;
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_evolution_immutable
    BEFORE UPDATE OR DELETE ON evolution
    FOR EACH ROW EXECUTE FUNCTION evolution_block_signed_mutation();
