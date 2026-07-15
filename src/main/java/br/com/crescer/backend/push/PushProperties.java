package br.com.crescer.backend.push;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do Web Push (RFC 8291/8292) do app da família. As chaves VAPID identificam este
 * servidor perante os serviços de push e vêm do ambiente (P-04); sem chaves, o push fica desligado
 * — fail-closed (P-07). A allowlist de hosts é a defesa anti-SSRF (A01): o endpoint de inscrição
 * vem do navegador do usuário, então só aceitamos destinos de serviços de push conhecidos.
 */
@ConfigurationProperties(prefix = "crescer.push")
public class PushProperties {

  /** Chave pública VAPID (ponto P-256 não comprimido, base64url) — vai ao navegador. */
  private String vapidPublicKey = "";

  /** Chave privada VAPID (escalar de 32 bytes, base64url) — assina o token de envio. */
  private String vapidPrivateKey = "";

  /** Contato do operador (mailto:), exigido pelo VAPID para o serviço de push falar conosco. */
  private String subject = "mailto:contato@crescer.local";

  /** Por quanto tempo o serviço de push guarda a mensagem se o aparelho estiver offline. */
  private Duration ttl = Duration.ofHours(24);

  /** Hosts de serviço de push aceitos (casa o host exato ou um subdomínio dele). */
  private List<String> allowedEndpointHosts =
      List.of(
          "fcm.googleapis.com",
          "updates.push.services.mozilla.com",
          "web.push.apple.com",
          "notify.windows.com");

  /** O push só funciona com o par VAPID completo; sem ele, tudo se comporta como desligado. */
  public boolean isConfigured() {
    return !vapidPublicKey.isBlank() && !vapidPrivateKey.isBlank();
  }

  public String getVapidPublicKey() {
    return vapidPublicKey;
  }

  public void setVapidPublicKey(String vapidPublicKey) {
    this.vapidPublicKey = vapidPublicKey;
  }

  public String getVapidPrivateKey() {
    return vapidPrivateKey;
  }

  public void setVapidPrivateKey(String vapidPrivateKey) {
    this.vapidPrivateKey = vapidPrivateKey;
  }

  public String getSubject() {
    return subject;
  }

  public void setSubject(String subject) {
    this.subject = subject;
  }

  public Duration getTtl() {
    return ttl;
  }

  public void setTtl(Duration ttl) {
    this.ttl = ttl;
  }

  public List<String> getAllowedEndpointHosts() {
    return allowedEndpointHosts;
  }

  public void setAllowedEndpointHosts(List<String> allowedEndpointHosts) {
    this.allowedEndpointHosts = allowedEndpointHosts;
  }
}
