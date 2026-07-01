-- Endereço do responsável, para a clínica contatar e localizar a família com facilidade.
-- Campos nulos (minimização LGPD e compatibilidade com responsáveis já cadastrados); o cadastro
-- pela tela coleta o máximo possível. Modelado como value object (alinhado ao FHIR Address).

ALTER TABLE guardian
    ADD COLUMN postal_code  VARCHAR(8),
    ADD COLUMN street       VARCHAR(160),
    ADD COLUMN number       VARCHAR(20),
    ADD COLUMN complement   VARCHAR(100),
    ADD COLUMN neighborhood VARCHAR(100),
    ADD COLUMN city         VARCHAR(100),
    ADD COLUMN state        VARCHAR(2);
