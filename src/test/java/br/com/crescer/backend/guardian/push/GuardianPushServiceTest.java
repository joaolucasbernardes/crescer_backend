package br.com.crescer.backend.guardian.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.push.dto.SavePushSubscriptionRequest;
import br.com.crescer.backend.push.PushProperties;
import br.com.crescer.backend.push.PushSubscription;
import br.com.crescer.backend.push.PushSubscriptionRepository;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Inscrição de push do responsável: allowlist anti-SSRF no endpoint (A01), validação das chaves de
 * cifra, upsert por dispositivo e cancelamento restrito ao dono (P-06).
 */
@ExtendWith(MockitoExtension.class)
class GuardianPushServiceTest {

  private static final String FCM_ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc123";

  @Mock private PushSubscriptionRepository subscriptions;
  @Mock private GuardianRepository guardians;
  @Mock private GuardianAccessGuard guard;

  private final PushProperties props = new PushProperties();
  private final UUID accountId = UUID.randomUUID();
  private final UUID guardianId = UUID.randomUUID();

  private GuardianPushService service;

  @BeforeEach
  void setUp() {
    props.setVapidPublicKey("public-key");
    props.setVapidPrivateKey("private-key");
    service = new GuardianPushService(subscriptions, guardians, guard, props);
  }

  private static String validP256dh() {
    byte[] point = new byte[65];
    point[0] = 0x04;
    return Base64.getUrlEncoder().withoutPadding().encodeToString(point);
  }

  private static String validAuth() {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[16]);
  }

  private Guardian guardian() {
    return new Guardian(new Clinic("Clínica"), "Maria", "12345678901", "maria@lar.com", "119");
  }

  @Test
  void subscribesNewDevice() {
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);
    when(guardians.findById(guardianId)).thenReturn(Optional.of(guardian()));
    when(subscriptions.findByEndpoint(FCM_ENDPOINT)).thenReturn(Optional.empty());

    service.subscribe(
        accountId, new SavePushSubscriptionRequest(FCM_ENDPOINT, validP256dh(), validAuth()));

    ArgumentCaptor<PushSubscription> saved = ArgumentCaptor.forClass(PushSubscription.class);
    verify(subscriptions).save(saved.capture());
    assertThat(saved.getValue().getEndpoint()).isEqualTo(FCM_ENDPOINT);
    assertThat(saved.getValue().getGuardian().getFullName()).isEqualTo("Maria");
  }

  @Test
  void renewsExistingDeviceInsteadOfDuplicating() {
    Guardian previousOwner = guardian();
    Guardian newOwner = guardian();
    PushSubscription existing =
        new PushSubscription(previousOwner, FCM_ENDPOINT, validP256dh(), validAuth());
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);
    when(guardians.findById(guardianId)).thenReturn(Optional.of(newOwner));
    when(subscriptions.findByEndpoint(FCM_ENDPOINT)).thenReturn(Optional.of(existing));

    String newAuth =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16});
    service.subscribe(
        accountId, new SavePushSubscriptionRequest(FCM_ENDPOINT, validP256dh(), newAuth));

    verify(subscriptions, never()).save(any());
    assertThat(existing.getGuardian()).isSameAs(newOwner);
    assertThat(existing.getAuth()).isEqualTo(newAuth);
  }

  @Test
  void rejectsEndpointOutsideAllowlist() {
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);

    assertThatExceptionOfType(ResponseStatusException.class)
        .isThrownBy(
            () ->
                service.subscribe(
                    accountId,
                    new SavePushSubscriptionRequest(
                        "https://atacante.example.com/push", validP256dh(), validAuth())))
        .satisfies(e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    verify(subscriptions, never()).save(any());
  }

  @Test
  void rejectsPlainHttpEndpoint() {
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);

    assertThatExceptionOfType(ResponseStatusException.class)
        .isThrownBy(
            () ->
                service.subscribe(
                    accountId,
                    new SavePushSubscriptionRequest(
                        "http://fcm.googleapis.com/fcm/send/abc", validP256dh(), validAuth())))
        .satisfies(e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void rejectsMalformedEncryptionKeys() {
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);

    assertThatExceptionOfType(ResponseStatusException.class)
        .isThrownBy(
            () ->
                service.subscribe(
                    accountId,
                    new SavePushSubscriptionRequest(FCM_ENDPOINT, "chave-curta", validAuth())))
        .satisfies(e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void refusesSubscriptionWhenPushIsDisabled() {
    props.setVapidPublicKey("");
    props.setVapidPrivateKey("");
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);

    assertThatExceptionOfType(ResponseStatusException.class)
        .isThrownBy(
            () ->
                service.subscribe(
                    accountId,
                    new SavePushSubscriptionRequest(FCM_ENDPOINT, validP256dh(), validAuth())))
        .satisfies(e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
  }

  @Test
  void unsubscribeOnlyTouchesOwnSubscription() {
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);
    when(subscriptions.findByEndpointAndGuardianId(FCM_ENDPOINT, guardianId))
        .thenReturn(Optional.empty());

    service.unsubscribe(accountId, FCM_ENDPOINT);

    verify(subscriptions, never()).delete(any());
  }

  @Test
  void unsubscribeDeletesOwnSubscription() {
    PushSubscription subscription =
        new PushSubscription(guardian(), FCM_ENDPOINT, validP256dh(), validAuth());
    when(guard.guardianIdFor(accountId)).thenReturn(guardianId);
    when(subscriptions.findByEndpointAndGuardianId(FCM_ENDPOINT, guardianId))
        .thenReturn(Optional.of(subscription));

    service.unsubscribe(accountId, FCM_ENDPOINT);

    verify(subscriptions).delete(subscription);
  }

  @Test
  void publicKeyReflectsConfiguration() {
    assertThat(service.publicKey()).contains("public-key");

    props.setVapidPrivateKey("");
    assertThat(service.publicKey()).isEmpty();
  }
}
