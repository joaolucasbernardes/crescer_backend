package br.com.crescer.backend.dose.dto;

import br.com.crescer.backend.allergy.dto.AllergyResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resultado do cálculo de dose: a dose recomendada (limitada pelo teto), o peso usado e as alergias
 * do paciente — sempre devolvidas para alertar o prescritor (RN-12).
 */
public record DoseCalculationResponse(
    String medicationName,
    BigDecimal weightKg,
    LocalDate weightMeasuredOn,
    BigDecimal mgPerKg,
    BigDecimal maxSingleDoseMg,
    BigDecimal recommendedDoseMg,
    boolean ceilingApplied,
    List<AllergyResponse> allergies) {}
