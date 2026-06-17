package br.com.crescer.backend.growth.lms;

import org.springframework.stereotype.Component;

/**
 * Cálculo de escore-z e percentil pelo método LMS da OMS, incluindo o ajuste para valores extremos
 * (|z| > 3) descrito no padrão. É só o cálculo estatístico — a sinalização não é diagnóstico
 * (RN-07). Os parâmetros LMS vêm das tabelas oficiais (ver {@link WhoGrowthReference}).
 */
@Component
public class LmsCalculator {

  private static final double ATTENTION = 2.0;
  private static final double ALERT = 3.0;

  /** Calcula escore-z (com ajuste de cauda da OMS), percentil e classificação para uma medida. */
  public GrowthResult evaluate(double measuredValue, LmsParameters lms) {
    double z = zScore(measuredValue, lms);
    double percentile = percentileFromZ(z) * 100.0;
    return new GrowthResult(z, percentile, classify(z));
  }

  /** Escore-z LMS: z = ((X/M)^L - 1) / (L·S), ou ln(X/M)/S quando L = 0. */
  public double zScore(double x, LmsParameters lms) {
    double l = lms.l();
    double m = lms.m();
    double s = lms.s();
    double z = l == 0.0 ? Math.log(x / m) / s : (Math.pow(x / m, l) - 1.0) / (l * s);
    return adjustExtreme(z, x, lms);
  }

  /**
   * Ajuste da OMS para |z| > 3: fora de ±3 SD a distribuição LMS é instável, então o z é
   * recalculado linearmente a partir da distância entre as bandas de 2 e 3 SD.
   */
  private double adjustExtreme(double z, double x, LmsParameters lms) {
    if (z > ALERT) {
      double sd3 = valueAtSd(3, lms);
      double sd2 = valueAtSd(2, lms);
      return 3.0 + (x - sd3) / (sd3 - sd2);
    }
    if (z < -ALERT) {
      double sd3 = valueAtSd(-3, lms);
      double sd2 = valueAtSd(-2, lms);
      return -3.0 + (x - sd3) / (sd2 - sd3);
    }
    return z;
  }

  /** Valor medido correspondente a um múltiplo {@code sd} de desvio-padrão, na escala LMS. */
  private double valueAtSd(int sd, LmsParameters lms) {
    return valueForZ(sd, lms);
  }

  /**
   * Inverso do escore-z na escala LMS: o valor medido X correspondente a um z dado — X =
   * M·(1+L·S·z)^(1/L), ou M·e^(S·z) quando L = 0. Base para desenhar as linhas de percentil da
   * curva (cada percentil corresponde a um z fixo).
   */
  public double valueForZ(double z, LmsParameters lms) {
    double l = lms.l();
    double m = lms.m();
    double s = lms.s();
    return l == 0.0 ? m * Math.exp(s * z) : m * Math.pow(1.0 + l * s * z, 1.0 / l);
  }

  private GrowthClassification classify(double z) {
    if (z > ALERT) {
      return GrowthClassification.ALERT_HIGH;
    }
    if (z < -ALERT) {
      return GrowthClassification.ALERT_LOW;
    }
    if (z > ATTENTION) {
      return GrowthClassification.ATTENTION_HIGH;
    }
    if (z < -ATTENTION) {
      return GrowthClassification.ATTENTION_LOW;
    }
    return GrowthClassification.NORMAL;
  }

  /** CDF da normal padrão via aproximação de Abramowitz-Stegun da função erro (erf). */
  public double percentileFromZ(double z) {
    return 0.5 * (1.0 + erf(z / Math.sqrt(2.0)));
  }

  private static double erf(double x) {
    double t = 1.0 / (1.0 + 0.3275911 * Math.abs(x));
    double y =
        1.0
            - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t
                    + 0.254829592)
                * t
                * Math.exp(-x * x);
    return Math.signum(x) * y;
  }
}
