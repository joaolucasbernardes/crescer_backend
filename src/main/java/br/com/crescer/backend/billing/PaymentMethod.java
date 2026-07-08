package br.com.crescer.backend.billing;

/** Forma de pagamento registrada no recebimento. */
public enum PaymentMethod {
  PIX,
  CREDIT_CARD,
  DEBIT_CARD,
  CASH,
  BANK_TRANSFER,
  HEALTH_INSURANCE
}
