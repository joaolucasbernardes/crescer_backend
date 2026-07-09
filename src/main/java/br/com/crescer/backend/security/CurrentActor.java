package br.com.crescer.backend.security;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Acesso ao usuário autenticado da requisição atual. O {@code subject} do JWT é o id do usuário
 * (ver {@code TokenService}); aqui ele é lido para registrar quem executou uma ação sensível e para
 * decidir o escopo de visibilidade por papel.
 */
public final class CurrentActor {

  private static final String ROLE_PREFIX = "ROLE_";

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

  /** Papéis do usuário atual (sem o prefixo {@code ROLE_}), lidos das authorities do contexto. */
  public static Set<String> roles() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null) {
      return Set.of();
    }
    return authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .filter(a -> a.startsWith(ROLE_PREFIX))
        .map(a -> a.substring(ROLE_PREFIX.length()))
        .collect(Collectors.toSet());
  }

  public static boolean hasAnyRole(String... candidates) {
    Set<String> mine = roles();
    for (String role : candidates) {
      if (mine.contains(role)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Verdadeiro se o usuário administra a clínica inteira (ADMIN ou SECRETARIA): enxerga todos os
   * pacientes. Um MEDICO sem esses papéis só enxerga os pacientes vinculados a ele (P-06).
   */
  public static boolean managesWholeClinic() {
    return hasAnyRole("ADMIN", "SECRETARIA");
  }
}
