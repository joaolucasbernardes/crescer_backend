package br.com.crescer.backend.auth.password;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração da redefinição de senha. O token vive pouco (janela curta reduz a exposição do link)
 * e o {@code link-base} é a página do frontend que recebe o token para o usuário escolher a nova
 * senha — vem do ambiente para casar com o domínio de cada instalação.
 */
@ConfigurationProperties(prefix = "crescer.security.password-reset")
public class PasswordResetProperties {

  /** Validade do link de redefinição. */
  private Duration tokenTtl = Duration.ofMinutes(30);

  /** Base do link enviado por e-mail; o token é anexado como {@code ?token=...}. */
  private String linkBase = "http://localhost:5173/redefinir-senha";

  public Duration getTokenTtl() {
    return tokenTtl;
  }

  public void setTokenTtl(Duration tokenTtl) {
    this.tokenTtl = tokenTtl;
  }

  public String getLinkBase() {
    return linkBase;
  }

  public void setLinkBase(String linkBase) {
    this.linkBase = linkBase;
  }
}
