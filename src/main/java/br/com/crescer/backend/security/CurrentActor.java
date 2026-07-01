package br.com.crescer.backend.security;

import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Acesso ao usuário autenticado da requisição atual. O {@code subject} do JWT é o id do usuário
 * (ver {@code TokenService}); aqui ele é lido para registrar quem executou uma ação sensível.
 */
public final class CurrentActor {

  private CurrentActor() {}

  /** Id do usuário autenticado, se houver um JWT no contexto. */
  public static Optional<UUID> id() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
      try {
        return Optional.of(UUID.fromString(jwt.getSubject()));
      } catch (IllegalArgumentException ignored) {
        return Optional.empty();
      }
    }
    return Optional.empty();
  }
}
