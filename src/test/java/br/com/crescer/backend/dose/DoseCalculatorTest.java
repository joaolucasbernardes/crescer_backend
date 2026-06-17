package br.com.crescer.backend.dose;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Cálculo de dose por peso com teto de segurança (RN-11). */
class DoseCalculatorTest {

  private final DoseCalculator calculator = new DoseCalculator();

  @Test
  void multipliesWeightByDosePerKg() {
    // 12 kg × 15 mg/kg = 180 mg, abaixo de um teto de 500 mg.
    DoseResult result =
        calculator.calculate(new BigDecimal("12"), new BigDecimal("15"), new BigDecimal("500"));

    assertThat(result.recommendedDoseMg()).isEqualByComparingTo("180.000");
    assertThat(result.ceilingApplied()).isFalse();
  }

  @Test
  void capsAtSafetyCeiling() {
    // 40 kg × 15 mg/kg = 600 mg, acima do teto de 500 mg -> limita a 500 mg.
    DoseResult result =
        calculator.calculate(new BigDecimal("40"), new BigDecimal("15"), new BigDecimal("500"));

    assertThat(result.recommendedDoseMg()).isEqualByComparingTo("500.000");
    assertThat(result.ceilingApplied()).isTrue();
  }

  @Test
  void doesNotCapWhenExactlyAtCeiling() {
    DoseResult result =
        calculator.calculate(new BigDecimal("10"), new BigDecimal("50"), new BigDecimal("500"));

    assertThat(result.recommendedDoseMg()).isEqualByComparingTo("500.000");
    assertThat(result.ceilingApplied()).isFalse();
  }

  @Test
  void handlesFractionalWeight() {
    // 7.5 kg × 10 mg/kg = 75 mg.
    DoseResult result =
        calculator.calculate(new BigDecimal("7.5"), new BigDecimal("10"), new BigDecimal("1000"));

    assertThat(result.recommendedDoseMg()).isEqualByComparingTo("75.000");
    assertThat(result.ceilingApplied()).isFalse();
  }
}
