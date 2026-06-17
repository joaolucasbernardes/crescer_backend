package br.com.crescer.backend.dose;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

/**
 * Cálculo de dose por peso com teto de segurança (RN-11): dose = peso × mg/kg, nunca acima do teto
 * informado para o medicamento. É só o cálculo aritmético — a decisão clínica é do médico.
 */
@Component
public class DoseCalculator {

  private static final int SCALE = 3;

  /**
   * Calcula a dose para o peso dado, limitando ao teto. Sinaliza quando o teto foi aplicado, para
   * deixar claro que a dose por peso excederia o máximo seguro.
   */
  public DoseResult calculate(BigDecimal weightKg, BigDecimal mgPerKg, BigDecimal maxSingleDoseMg) {
    BigDecimal raw = weightKg.multiply(mgPerKg);
    boolean ceilingApplied = raw.compareTo(maxSingleDoseMg) > 0;
    BigDecimal dose = ceilingApplied ? maxSingleDoseMg : raw;
    return new DoseResult(dose.setScale(SCALE, RoundingMode.HALF_UP), ceilingApplied);
  }
}
