-- Dados fiscais da clínica para o cabeçalho do recibo. Todos opcionais, preenchidos pelo ADMIN em
-- "Dados da clínica". O recibo grava esses valores em snapshot no momento da emissão (P-05).

ALTER TABLE clinic
    ADD COLUMN cnpj                        VARCHAR(18),
    ADD COLUMN address                     VARCHAR(300),
    ADD COLUMN phone                       VARCHAR(20),
    ADD COLUMN receipt_issuer_name         VARCHAR(160),
    ADD COLUMN receipt_issuer_registration VARCHAR(60);
