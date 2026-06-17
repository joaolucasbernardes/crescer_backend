package br.com.crescer.backend.dose;

import java.math.BigDecimal;

/**
 * Resultado do cálculo de dose: a dose recomendada (já limitada pelo teto, se aplicável) e se o
 * teto de segurança foi atingido.
 */
public record DoseResult(BigDecimal recommendedDoseMg, boolean ceilingApplied) {}
