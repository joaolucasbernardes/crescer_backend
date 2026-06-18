package br.com.crescer.backend.prescription.dto;

import br.com.crescer.backend.prescription.MedicationRoute;
import java.util.UUID;

/** Item de uma prescrição na resposta da API. */
public record PrescriptionItemResponse(
    UUID id,
    String medicationName,
    String dosage,
    MedicationRoute route,
    String frequency,
    Integer durationDays,
    String instructions) {}
