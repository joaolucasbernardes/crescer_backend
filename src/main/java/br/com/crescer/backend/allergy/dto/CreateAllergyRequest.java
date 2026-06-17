package br.com.crescer.backend.allergy.dto;

import br.com.crescer.backend.allergy.AllergySeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Dados para registrar uma alergia. */
public record CreateAllergyRequest(
    @NotBlank @Size(max = 160) String substance,
    @Size(max = 500) String reaction,
    @NotNull AllergySeverity severity,
    @NotNull @PastOrPresent LocalDate recordedOn) {}
