package br.com.crescer.backend.billing;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.billing.dto.ChargeResponse;

/**
 * Converte a cobrança em resposta. O recibo ({@code receiptId}/{@code receiptNumber}) vem de fora e
 * é nulo enquanto a cobrança não foi paga. Estático, sem regra de negócio.
 */
public final class ChargeMapper {

  private ChargeMapper() {}

  public static ChargeResponse toResponse(Charge c, Receipt receipt) {
    Appointment appointment = c.getAppointment();
    ServiceType serviceType = c.getServiceType();
    return new ChargeResponse(
        c.getId(),
        c.getPatient().getId(),
        c.getPatient().getFullName(),
        appointment == null ? null : appointment.getId(),
        serviceType == null ? null : serviceType.getId(),
        c.getDescription(),
        c.getAmount(),
        c.getStatus(),
        c.getPaymentMethod(),
        c.getInstallments(),
        c.getPaidAt(),
        c.getPayerName(),
        c.getPayerDocument(),
        c.getNotes(),
        receipt == null ? null : receipt.getId(),
        receipt == null ? null : receipt.getNumber(),
        c.getCreatedAt());
  }
}
