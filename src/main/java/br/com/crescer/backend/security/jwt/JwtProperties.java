package br.com.crescer.backend.security.jwt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parâmetros de emissão de JWT. */
@ConfigurationProperties(prefix = "crescer.security.jwt")
public class JwtProperties {

  /** Emissor (claim iss). */
  private String issuer = "crescer";

  /** Validade do access token (curta). */
  private Duration accessTtl = Duration.ofMinutes(15);

  /** Validade do refresh token. */
  private Duration refreshTtl = Duration.ofDays(7);

  public String getIssuer() {
    return issuer;
  }

  public void setIssuer(String issuer) {
    this.issuer = issuer;
  }

  public Duration getAccessTtl() {
    return accessTtl;
  }

  public void setAccessTtl(Duration accessTtl) {
    this.accessTtl = accessTtl;
  }

  public Duration getRefreshTtl() {
    return refreshTtl;
  }

  public void setRefreshTtl(Duration refreshTtl) {
    this.refreshTtl = refreshTtl;
  }
}
