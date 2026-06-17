package br.com.crescer.backend.dose.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Parâmetros do cálculo de dose: medicamento, dose por kg e teto de segurança (RN-11). */
public record DoseCalculationRequest(
    @NotBlank @Size(max = 160) String medicationName,
    @NotNull @Positive BigDecimal mgPerKg,
    @NotNull @Positive BigDecimal maxSingleDoseMg) {}
