package br.com.crescer.backend.growth;

import br.com.crescer.backend.growth.lms.GrowthIndicator;

/** Tipo de medida antropométrica e o indicador da OMS correspondente. */
public enum MeasurementType {
  WEIGHT(GrowthIndicator.WEIGHT_FOR_AGE),
  HEIGHT(GrowthIndicator.HEIGHT_FOR_AGE),
  HEAD_CIRCUMFERENCE(GrowthIndicator.HEAD_CIRCUMFERENCE_FOR_AGE),
  // Derivado de peso e estatura (peso ÷ altura²): não é digitado nem persistido, só calculado.
  BMI(GrowthIndicator.BMI_FOR_AGE);

  private final GrowthIndicator whoIndicator;

  MeasurementType(GrowthIndicator whoIndicator) {
    this.whoIndicator = whoIndicator;
  }

  public GrowthIndicator indicator() {
    return whoIndicator;
  }
}
