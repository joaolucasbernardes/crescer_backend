package br.com.crescer.backend.tenant;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Define o tenant da requisição a partir do {@code clinic_id} do JWT autenticado e o limpa ao final
 * (essencial em pool de threads, para não vazar entre requisições). Roda dentro da cadeia de
 * segurança, após a autenticação.
 */
public class TenantContextFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    try {
      Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
      if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
        UUID clinicId = parseUuid(jwt.getClaimAsString("clinic_id"));
        if (clinicId != null) {
          TenantContext.setClinicId(clinicId);
        }
      }
      chain.doFilter(request, response);
    } finally {
      TenantContext.clear();
    }
  }

  private static UUID parseUuid(String value) {
    if (value == null) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
