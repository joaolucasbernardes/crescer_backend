package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.ReceiptResponse;

/** Converte o recibo em resposta. Estático, sem regra de negócio. */
public final class ReceiptMapper {

  private ReceiptMapper() {}

  public static ReceiptResponse toResponse(Receipt r) {
    return new ReceiptResponse(
        r.getId(),
        r.getNumber(),
        r.getIssuedAt(),
        r.getAmount(),
        r.getDescription(),
        r.getPatientName(),
        r.getPayerName(),
        r.getPayerDocument(),
        r.getPaymentMethod(),
        r.getInstallments(),
        r.getClinicName(),
        r.getClinicCnpj(),
        r.getClinicAddress(),
        r.getClinicPhone(),
        r.getIssuerName(),
        r.getIssuerRegistration(),
        r.getVoidedAt());
  }
}
