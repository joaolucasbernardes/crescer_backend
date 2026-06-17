package br.com.crescer.backend.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Origens permitidas no CORS (o frontend do médico e, no futuro, o app da família). Configurado por
 * ambiente; lista vazia nega qualquer origem cruzada (deny-by-default, P-01).
 */
@ConfigurationProperties(prefix = "crescer.web.cors")
public class CorsProperties {

  private List<String> allowedOrigins = List.of();

  public List<String> getAllowedOrigins() {
    return allowedOrigins;
  }

  public void setAllowedOrigins(List<String> allowedOrigins) {
    this.allowedOrigins = allowedOrigins;
  }
}
