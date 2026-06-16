package br.com.crescer.backend.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Resposta do login, que pode estar em três estados: autenticado (com tokens), desafio de MFA
 * pendente ou primeira configuração de MFA (devolve o segredo e a URI {@code otpauth://} para o app
 * autenticador). Campos nulos são omitidos do JSON.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LoginResponse(
    String status, TokenResponse tokens, String mfaSecret, String otpauthUri) {

  public static LoginResponse authenticated(TokenResponse tokens) {
    return new LoginResponse("AUTHENTICATED", tokens, null, null);
  }

  public static LoginResponse mfaRequired() {
    return new LoginResponse("MFA_REQUIRED", null, null, null);
  }

  public static LoginResponse mfaSetupRequired(String secret, String otpauthUri) {
    return new LoginResponse("MFA_SETUP_REQUIRED", null, secret, otpauthUri);
  }
}
