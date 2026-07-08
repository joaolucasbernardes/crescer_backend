package br.com.crescer.backend.billing;

/** Categoria de um tipo de atendimento — dá cor/rótulo na interface e agrupa os relatórios. */
public enum ServiceTypeKind {
  CONSULTATION,
  URGENT,
  RETURN,
  PROCEDURE,
  TELEMEDICINE,
  OTHER
}
