package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.ChargeStatus;
import br.com.crescer.backend.billing.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Cobrança exposta à interface. {@code receiptId}/{@code receiptNumber} vêm preenchidos quando já
 * há recibo emitido (cobrança paga).
 */
public record ChargeResponse(
    UUID id,
    UUID patientId,
    String patientName,
    UUID appointmentId,
    UUID serviceTypeId,
    String description,
    BigDecimal amount,
    ChargeStatus status,
    PaymentMethod paymentMethod,
    Integer installments,
    Instant paidAt,
    String payerName,
    String payerDocument,
    String notes,
    UUID receiptId,
    Long receiptNumber,
    Instant createdAt) {}
