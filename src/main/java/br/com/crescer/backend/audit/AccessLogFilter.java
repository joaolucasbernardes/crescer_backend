package br.com.crescer.backend.audit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Registra na auditoria todo acesso às rotas da API (P-03, RN-04): quem, quando, o quê e o
 * resultado. Roda dentro da cadeia de segurança, depois da autenticação, para enxergar o ator do
 * JWT. O registro é best-effort: uma falha de auditoria é logada, mas não derruba a resposta já
 * enviada — a auditoria transacional estrita acompanha cada escrita clínica (a vir).
 */
public class AccessLogFilter extends OncePerRequestFilter {

  private static final Logger LOG = LoggerFactory.getLogger(AccessLogFilter.class);
  private static final String API_PREFIX = "/api/v1/";

  private final AuditService auditService;

  public AccessLogFilter(AuditService auditService) {
    this.auditService = auditService;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith(API_PREFIX);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    try {
      chain.doFilter(request, response);
    } finally {
      String uri = request.getRequestURI();
      try {
        auditService.record(buildEntry(request, response));
      } catch (RuntimeException e) {
        LOG.error("Falha ao registrar auditoria de acesso para {}", uri, e);
      }
    }
  }

  private AuditEntry buildEntry(HttpServletRequest request, HttpServletResponse response) {
    UUID actorUserId = null;
    String actorEmail = null;
    UUID clinicId = null;

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
      actorUserId = parseUuid(jwt.getSubject());
      actorEmail = jwt.getClaimAsString("email");
      clinicId = parseUuid(jwt.getClaimAsString("clinic_id"));
    }

    return new AuditEntry(
        Instant.now(),
        actorUserId,
        actorEmail,
        clinicId,
        "ACCESS",
        request.getMethod(),
        request.getRequestURI(),
        response.getStatus(),
        request.getRemoteAddr());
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
