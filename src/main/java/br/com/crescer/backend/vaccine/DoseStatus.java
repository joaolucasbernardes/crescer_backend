package br.com.crescer.backend.vaccine;

/** Situação de uma dose prevista para a criança. */
public enum DoseStatus {
  APPLIED, // já aplicada
  SCHEDULED, // idade recomendada ainda não chegou
  DUE, // idade recomendada chegou (dentro da janela), ainda não aplicada
  OVERDUE // passou da idade recomendada além da janela, ainda não aplicada
}
