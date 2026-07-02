package br.com.crescer.backend.telemedicine;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração da teleconsulta (LiveKit). Chaves e segredo vêm do ambiente; nada versionado (P-04).
 * A janela de acesso limita quando médico/responsável podem entrar na sala em torno do horário.
 */
@ConfigurationProperties(prefix = "crescer.telemedicine")
public class TelemedicineProperties {

  /** URL do servidor LiveKit que o cliente usa para conectar (ex.: wss://host:7880). */
  private String serverUrl = "";

  private String apiKey = "";
  private String apiSecret = "";

  /** Validade do token de acesso à sala (curta — o cliente reentra se precisar). */
  private Duration tokenTtl = Duration.ofMinutes(30);

  /** Quanto antes do horário marcado a sala aceita entrada. */
  private Duration joinBefore = Duration.ofMinutes(15);

  /** Até quanto depois do horário marcado a sala aceita entrada. */
  private Duration joinAfter = Duration.ofMinutes(90);

  public String getServerUrl() {
    return serverUrl;
  }

  public void setServerUrl(String serverUrl) {
    this.serverUrl = serverUrl;
  }

  public String getApiKey() {
    return apiKey;
  }

  public void setApiKey(String apiKey) {
    this.apiKey = apiKey;
  }

  public String getApiSecret() {
    return apiSecret;
  }

  public void setApiSecret(String apiSecret) {
    this.apiSecret = apiSecret;
  }

  public Duration getTokenTtl() {
    return tokenTtl;
  }

  public void setTokenTtl(Duration tokenTtl) {
    this.tokenTtl = tokenTtl;
  }

  public Duration getJoinBefore() {
    return joinBefore;
  }

  public void setJoinBefore(Duration joinBefore) {
    this.joinBefore = joinBefore;
  }

  public Duration getJoinAfter() {
    return joinAfter;
  }

  public void setJoinAfter(Duration joinAfter) {
    this.joinAfter = joinAfter;
  }
}
