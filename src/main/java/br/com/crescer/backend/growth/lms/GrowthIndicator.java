package br.com.crescer.backend.growth.lms;

/** Indicador antropométrico da OMS, base da curva (cada um tem tabela LMS por sexo e idade). */
public enum GrowthIndicator {
  WEIGHT_FOR_AGE("weight-for-age"),
  HEIGHT_FOR_AGE("height-for-age"),
  HEAD_CIRCUMFERENCE_FOR_AGE("head-circumference-for-age"),
  BMI_FOR_AGE("bmi-for-age");

  private final String slug;

  GrowthIndicator(String slug) {
    this.slug = slug;
  }

  public String fileName() {
    return slug;
  }
}
