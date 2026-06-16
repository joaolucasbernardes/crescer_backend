package br.com.crescer.backend.auth.dto;

import br.com.crescer.backend.security.jwt.TokenPair;

/** Resposta de login/refresh. */
public record TokenResponse(
    String accessToken, String refreshToken, String tokenType, long expiresIn) {

  public static TokenResponse of(TokenPair pair) {
    return new TokenResponse(
        pair.accessToken(), pair.refreshToken(), "Bearer", pair.expiresInSeconds());
  }
}
