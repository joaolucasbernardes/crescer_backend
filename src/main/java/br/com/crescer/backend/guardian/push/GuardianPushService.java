package br.com.crescer.backend.guardian.push;

import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.push.dto.SavePushSubscriptionRequest;
import br.com.crescer.backend.push.PushEndpoints;
import br.com.crescer.backend.push.PushProperties;
import br.com.crescer.backend.push.PushSubscription;
import br.com.crescer.backend.push.PushSubscriptionRepository;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Inscrição de Web Push do responsável. A conta autenticada só mexe nas próprias inscrições (P-06);
 * o endpoint enviado pelo navegador é validado contra a allowlist de serviços de push antes de ser
 * aceito (anti-SSRF, A01) e as chaves de cifra são conferidas na entrada.
 */
@Service
@EnableConfigurationProperties(PushProperties.class)
public class GuardianPushService {

  private static final int PUBLIC_KEY_LENGTH = 65;
  private static final int AUTH_SECRET_LENGTH = 16;

  private final PushSubscriptionRepository subscriptions;
  private final GuardianRepository guardians;
  private final GuardianAccessGuard guard;
  private final PushProperties props;

  public GuardianPushService(
      PushSubscriptionRepository subscriptions,
      GuardianRepository guardians,
      GuardianAccessGuard guard,
      PushProperties props) {
    this.subscriptions = subscriptions;
    this.guardians = guardians;
    this.guard = guard;
    this.props = props;
  }

  /** Chave pública VAPID, quando o push está habilitado neste servidor. */
  public Optional<String> publicKey() {
    return props.isConfigured() ? Optional.of(props.getVapidPublicKey()) : Optional.empty();
  }

  /** Registra (ou renova) a inscrição deste dispositivo para o responsável autenticado. */
  @Transactional
  public void subscribe(UUID accountId, SavePushSubscriptionRequest request) {
    UUID guardianId = guard.guardianIdFor(accountId);
    if (!props.isConfigured()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Notificações não estão habilitadas neste servidor.");
    }
    validateEndpoint(request.endpoint());
    validateKeys(request.p256dh(), request.auth());
    Guardian guardian =
        guardians
            .findById(guardianId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Conta sem acesso."));
    subscriptions
        .findByEndpoint(request.endpoint())
        .ifPresentOrElse(
            existing -> existing.renew(guardian, request.p256dh(), request.auth()),
            () ->
                subscriptions.save(
                    new PushSubscription(
                        guardian, request.endpoint(), request.p256dh(), request.auth())));
  }

  /** Cancela a inscrição do dispositivo, se pertencer ao responsável autenticado (idempotente). */
  @Transactional
  public void unsubscribe(UUID accountId, String endpoint) {
    UUID guardianId = guard.guardianIdFor(accountId);
    subscriptions
        .findByEndpointAndGuardianId(endpoint, guardianId)
        .ifPresent(subscriptions::delete);
  }

  private void validateEndpoint(String raw) {
    URI endpoint;
    try {
      endpoint = new URI(raw);
    } catch (URISyntaxException e) {
      throw badEndpoint(e);
    }
    if (!PushEndpoints.isAllowed(endpoint, props.getAllowedEndpointHosts())) {
      throw badEndpoint(null);
    }
  }

  private static void validateKeys(String p256dh, String auth) {
    byte[] point;
    byte[] secret;
    try {
      point = Base64.getUrlDecoder().decode(p256dh);
      secret = Base64.getUrlDecoder().decode(auth);
    } catch (IllegalArgumentException e) {
      throw badKeys(e);
    }
    if (point.length != PUBLIC_KEY_LENGTH
        || point[0] != 0x04
        || secret.length != AUTH_SECRET_LENGTH) {
      throw badKeys(null);
    }
  }

  private static ResponseStatusException badEndpoint(Throwable cause) {
    return new ResponseStatusException(
        HttpStatus.BAD_REQUEST, "Endereço de notificação não reconhecido.", cause);
  }

  private static ResponseStatusException badKeys(Throwable cause) {
    return new ResponseStatusException(
        HttpStatus.BAD_REQUEST, "Chaves de notificação inválidas.", cause);
  }
}
