package br.com.crescer.backend.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Dá a cada requisição um id de correlação no MDC ({@code requestId}) e o devolve no cabeçalho
 * {@code X-Request-Id} — assim toda linha de log da requisição (e das tarefas assíncronas que ela
 * dispara, via propagação do MDC) pode ser amarrada. Roda primeiro (antes da segurança) para valer
 * no request inteiro. O id vindo do cliente é aceito, porém saneado (evita injeção no log).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

  static final String HEADER = "X-Request-Id";
  static final String MDC_KEY = "requestId";
  private static final int MAX_LENGTH = 64;

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String requestId = resolve(request.getHeader(HEADER));
    MDC.put(MDC_KEY, requestId);
    response.setHeader(HEADER, requestId);
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(MDC_KEY);
    }
  }

  /** Reusa o id do cliente se for aceitável; senão gera um. Saneia para não poluir/forjar o log. */
  private static String resolve(String incoming) {
    if (incoming == null) {
      return UUID.randomUUID().toString();
    }
    String cleaned = incoming.replaceAll("[^A-Za-z0-9._-]", "");
    if (cleaned.isEmpty()) {
      return UUID.randomUUID().toString();
    }
    return cleaned.length() > MAX_LENGTH ? cleaned.substring(0, MAX_LENGTH) : cleaned;
  }
}
