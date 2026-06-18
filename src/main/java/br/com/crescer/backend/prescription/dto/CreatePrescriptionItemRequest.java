package br.com.crescer.backend.prescription.dto;

import br.com.crescer.backend.prescription.MedicationRoute;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Um item da prescrição: medicamento, posologia, via, frequência e duração. */
public record CreatePrescriptionItemRequest(
    @NotBlank @Size(max = 160) String medicationName,
    @NotBlank @Size(max = 120) String dosage,
    @NotNull MedicationRoute route,
    @NotBlank @Size(max = 120) String frequency,
    @Positive Integer durationDays,
    @Size(max = 500) String instructions) {}
