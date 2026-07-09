package br.com.crescer.backend.user;

/**
 * Papéis de acesso. Acesso é por perfil, com o mínimo necessário (RN-18). Todo perfil interno exige
 * segundo fator no login (RN-19) — inclusive a secretária, que acessa dado sensível de criança.
 * {@link #isClinical()} distingue, à parte, quem edita conteúdo clínico (MEDICO/ADMIN).
 */
public enum Role {
  ADMIN,
  MEDICO,
  SECRETARIA;

  /**
   * Perfis que editam conteúdo clínico (prontuário, dose, prescrição) — não inclui a secretária.
   */
  public boolean isClinical() {
    return this == MEDICO || this == ADMIN;
  }
}
