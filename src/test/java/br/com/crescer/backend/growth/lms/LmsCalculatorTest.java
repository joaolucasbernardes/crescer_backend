package br.com.crescer.backend.growth.lms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/**
 * Verifica o cálculo LMS contra a definição matemática, usando parâmetros sintéticos de resultado
 * conhecido — independe da exatidão das tabelas de referência da OMS.
 */
class LmsCalculatorTest {

  private final LmsCalculator calculator = new LmsCalculator();

  @Test
  void medianValueGivesZeroAndFiftiethPercentile() {
    LmsParameters lms = new LmsParameters(1.0, 10.0, 0.1);

    GrowthResult result = calculator.evaluate(10.0, lms);

    assertThat(result.zScore()).isCloseTo(0.0, within(1e-9));
    assertThat(result.percentile()).isCloseTo(50.0, within(1e-3));
    assertThat(result.classification()).isEqualTo(GrowthClassification.NORMAL);
  }

  @Test
  void computesZScoreForNonZeroL() {
    // Com L=1, M=10, S=0.1: z = (x/10 - 1)/0.1 = x - 10. Logo x=11 -> z=1.
    LmsParameters lms = new LmsParameters(1.0, 10.0, 0.1);

    assertThat(calculator.zScore(11.0, lms)).isCloseTo(1.0, within(1e-9));
  }

  @Test
  void computesZScoreForZeroL() {
    // Com L=0: z = ln(x/M)/S. Para x = M*e^S, z = 1.
    LmsParameters lms = new LmsParameters(0.0, 10.0, 0.1);

    assertThat(calculator.zScore(10.0 * Math.exp(0.1), lms)).isCloseTo(1.0, within(1e-9));
  }

  @Test
  void valueForZeroZIsTheMedian() {
    LmsParameters lms = new LmsParameters(0.7, 9.5, 0.12);

    assertThat(calculator.valueForZ(0.0, lms)).isCloseTo(9.5, within(1e-9));
  }

  @Test
  void valueForZIsInverseOfZScore() {
    // valueForZ deve desfazer zScore: partindo de um z, o valor recuperado reproduz o mesmo z.
    LmsParameters lms = new LmsParameters(-0.3, 12.0, 0.09);

    double value = calculator.valueForZ(1.5, lms);
    assertThat(calculator.zScore(value, lms)).isCloseTo(1.5, within(1e-9));
  }

  @Test
  void normalCdfMatchesKnownPercentiles() {
    assertThat(calculator.percentileFromZ(0.0)).isCloseTo(0.5, within(1e-4));
    assertThat(calculator.percentileFromZ(1.0)).isCloseTo(0.8413, within(1e-3));
    assertThat(calculator.percentileFromZ(1.96)).isCloseTo(0.975, within(1e-3));
    assertThat(calculator.percentileFromZ(-1.96)).isCloseTo(0.025, within(1e-3));
  }

  @Test
  void flagsAttentionBeyondTwoSd() {
    LmsParameters lms = new LmsParameters(1.0, 10.0, 0.1);

    // x=12.5 -> z=2.5 (entre 2 e 3 SD): atenção, não alerta.
    GrowthResult attention = calculator.evaluate(12.5, lms);
    assertThat(attention.zScore()).isCloseTo(2.5, within(1e-9));
    assertThat(attention.classification()).isEqualTo(GrowthClassification.ATTENTION_HIGH);
  }

  @Test
  void flagsAlertBeyondThreeSd() {
    LmsParameters lms = new LmsParameters(1.0, 10.0, 0.1);

    // x=14 -> z=4 (>3 SD): alerta.
    GrowthResult alert = calculator.evaluate(14.0, lms);
    assertThat(alert.zScore()).isGreaterThan(3.0);
    assertThat(alert.classification()).isEqualTo(GrowthClassification.ALERT_HIGH);

    GrowthResult alertLow = calculator.evaluate(6.0, lms);
    assertThat(alertLow.zScore()).isLessThan(-3.0);
    assertThat(alertLow.classification()).isEqualTo(GrowthClassification.ALERT_LOW);
  }
}
