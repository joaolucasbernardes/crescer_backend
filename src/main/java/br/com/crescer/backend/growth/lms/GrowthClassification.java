package br.com.crescer.backend.growth.lms;

/**
 * Sinalização do escore-z, sem diagnosticar (RN-07): apenas indica o quão distante da mediana o
 * valor está, para chamar atenção do médico.
 */
public enum GrowthClassification {
  NORMAL, // |z| <= 2
  ATTENTION_LOW, // -3 <= z < -2
  ATTENTION_HIGH, // 2 < z <= 3
  ALERT_LOW, // z < -3
  ALERT_HIGH // z > 3
}
