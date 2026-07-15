package br.com.crescer.backend.push;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Entrega de Web Push aos dispositivos do responsável, fora do ciclo da requisição (Seção 11). O
 * conteúdo — que pode citar o nome da criança — vai cifrado de ponta a ponta (RFC 8291): o serviço
 * de push do fabricante repassa bytes que não consegue ler (LGPD). Endpoint que o serviço declarar
 * morto (404/410) é removido na hora; endpoint fora da allowlist nunca é chamado (anti-SSRF, A01).
 */
@Component
@EnableConfigurationProperties(PushProperties.class)
public class WebPushSender {

  private static final Logger LOG = LoggerFactory.getLogger(WebPushSender.class);

  // O serviço de push responde 404/410 quando o navegador cancelou/renovou a inscrição.
  private static final int STATUS_NOT_FOUND = 404;
  private static final int STATUS_GONE = 410;
  private static final int FIRST_NON_SUCCESS_STATUS = 300;

  private final PushSubscriptionRepository subscriptions;
  private final VapidTokenFactory vapid;
  private final PushProperties props;
  private final ObjectMapper json;
  private final HttpClient http;

  public WebPushSender(
      PushSubscriptionRepository subscriptions,
      VapidTokenFactory vapid,
      PushProperties props,
      ObjectMapper json) {
    this.subscriptions = subscriptions;
    this.vapid = vapid;
    this.props = props;
    this.json = json;
    this.http =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();
  }

  /** Há para onde notificar? (Usado para decidir se o lembrete conta como entregável.) */
  public boolean hasSubscriptions(UUID guardianId) {
    return props.isConfigured() && subscriptions.existsByGuardianId(guardianId);
  }

  /** Notifica todos os dispositivos inscritos do responsável. Sem chaves VAPID, não faz nada. */
  @Async
  public void sendToGuardian(UUID guardianId, String title, String body) {
    if (!props.isConfigured()) {
      return;
    }
    byte[] payload;
    try {
      payload = json.writeValueAsBytes(Map.of("title", title, "body", body));
    } catch (JsonProcessingException e) {
      String reason = e.getMessage();
      LOG.warn("Não foi possível montar o conteúdo do push: {}", reason);
      return;
    }
    for (PushSubscription subscription : subscriptions.findByGuardianId(guardianId)) {
      send(subscription, payload);
    }
  }

  private void send(PushSubscription subscription, byte[] payload) {
    UUID subscriptionId = subscription.getId();
    URI endpoint = URI.create(subscription.getEndpoint());
    if (!PushEndpoints.isAllowed(endpoint, props.getAllowedEndpointHosts())) {
      // A allowlist pode ter mudado desde a inscrição; melhor descartar do que chamar (A01).
      LOG.warn("Inscrição {} com endpoint fora da allowlist; removendo.", subscriptionId);
      subscriptions.deleteByEndpoint(subscription.getEndpoint());
      return;
    }
    try {
      byte[] message =
          WebPushCrypto.encrypt(
              payload,
              Base64.getUrlDecoder().decode(subscription.getP256dh()),
              Base64.getUrlDecoder().decode(subscription.getAuth()));
      HttpRequest request =
          HttpRequest.newBuilder(endpoint)
              .timeout(Duration.ofSeconds(20))
              .header("Authorization", vapid.authorizationHeader(origin(endpoint)))
              .header("Content-Encoding", "aes128gcm")
              .header("Content-Type", "application/octet-stream")
              .header("TTL", String.valueOf(props.getTtl().toSeconds()))
              .header("Urgency", "normal")
              .POST(HttpRequest.BodyPublishers.ofByteArray(message))
              .build();
      HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
      int status = response.statusCode();
      if (status == STATUS_NOT_FOUND || status == STATUS_GONE) {
        // O navegador cancelou/renovou a inscrição; o endpoint antigo não volta mais.
        subscriptions.deleteByEndpoint(subscription.getEndpoint());
      } else if (status >= FIRST_NON_SUCCESS_STATUS) {
        LOG.warn("Serviço de push respondeu {} para a inscrição {}.", status, subscriptionId);
      }
    } catch (GeneralSecurityException | IllegalArgumentException | IOException e) {
      String reason = e.getMessage();
      LOG.warn("Falha ao enviar push da inscrição {}: {}", subscriptionId, reason);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static String origin(URI endpoint) {
    return endpoint.getScheme() + "://" + endpoint.getHost();
  }
}
