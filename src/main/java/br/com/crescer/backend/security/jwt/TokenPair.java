package br.com.crescer.backend.security.jwt;

/**
 * Par de tokens emitido no login/refresh. {@code expiresInSeconds} é a validade do access token.
 */
public record TokenPair(String accessToken, String refreshToken, long expiresInSeconds) {}
