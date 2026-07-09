package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Dados do recibo para renderização (impressão pelo sistema e, no futuro, e-mail). */
public record ReceiptResponse(
    UUID id,
    long number,
    Instant issuedAt,
    BigDecimal amount,
    String description,
    String patientName,
    String payerName,
    String payerDocument,
    PaymentMethod paymentMethod,
    Integer installments,
    String clinicName,
    String clinicCnpj,
    String clinicAddress,
    String clinicPhone,
    String issuerName,
    String issuerRegistration,
    Instant voidedAt) {}
