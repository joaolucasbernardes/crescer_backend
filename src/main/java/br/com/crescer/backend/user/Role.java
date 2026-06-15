package br.com.crescer.backend.user;

/**
 * Papéis de acesso. Acesso é por perfil, com o mínimo necessário (RN-18). MEDICO e ADMIN são perfis
 * clínicos (exigem MFA); SECRETARIA tem acesso administrativo restrito.
 */
public enum Role {
  ADMIN,
  MEDICO,
  SECRETARIA;

  /** Perfis que lidam com conteúdo clínico e, por isso, exigem segundo fator (RN-19). */
  public boolean isClinical() {
    return this == MEDICO || this == ADMIN;
  }
}
