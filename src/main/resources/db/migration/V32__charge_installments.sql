-- Parcelas do pagamento no cartão de crédito (1 = à vista; 2..12 = parcelado). Nulo nas demais
-- formas de pagamento. Fica em snapshot no recibo, como os outros dados do pagamento.
ALTER TABLE charge ADD COLUMN installments INTEGER;
ALTER TABLE receipt ADD COLUMN installments INTEGER;
