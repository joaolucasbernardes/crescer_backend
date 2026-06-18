package br.com.crescer.backend.prescription.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Prescrição emitida, com seus itens. */
public record PrescriptionResponse(
    UUID id,
    UUID prescribedById,
    String notes,
    Instant createdAt,
    List<PrescriptionItemResponse> items) {}
