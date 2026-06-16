package br.com.crescer.backend.growth;

import br.com.crescer.backend.growth.lms.GrowthIndicator;

/** Tipo de medida antropométrica e o indicador da OMS correspondente. */
public enum MeasurementType {
  WEIGHT(GrowthIndicator.WEIGHT_FOR_AGE),
  HEIGHT(GrowthIndicator.HEIGHT_FOR_AGE),
  HEAD_CIRCUMFERENCE(GrowthIndicator.HEAD_CIRCUMFERENCE_FOR_AGE);

  private final GrowthIndicator whoIndicator;

  MeasurementType(GrowthIndicator whoIndicator) {
    this.whoIndicator = whoIndicator;
  }

  public GrowthIndicator indicator() {
    return whoIndicator;
  }
}
