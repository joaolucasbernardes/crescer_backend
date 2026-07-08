package br.com.crescer.backend.billing;

/** Situação de uma conta a receber. PAGA é terminal (correção = estorno, que leva a CANCELADA). */
public enum ChargeStatus {
  PENDING,
  PAID,
  CANCELLED
}
