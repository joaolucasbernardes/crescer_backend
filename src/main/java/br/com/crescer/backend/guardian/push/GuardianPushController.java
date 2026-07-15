package br.com.crescer.backend.guardian.push;

import br.com.crescer.backend.guardian.push.dto.DeletePushSubscriptionRequest;
import br.com.crescer.backend.guardian.push.dto.PushPublicKeyResponse;
import br.com.crescer.backend.guardian.push.dto.SavePushSubscriptionRequest;
import br.com.crescer.backend.security.CurrentActor;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Web Push do app da família: chave pública e inscrições do dispositivo do responsável. */
@RestController
@RequestMapping("/api/v1/guardian/push")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianPushController {

  private final GuardianPushService service;

  public GuardianPushController(GuardianPushService service) {
    this.service = service;
  }

  /** 204 quando o push não está habilitado — o app esconde a opção. */
  @GetMapping("/public-key")
  public ResponseEntity<PushPublicKeyResponse> publicKey() {
    return service
        .publicKey()
        .map(key -> ResponseEntity.ok(new PushPublicKeyResponse(key)))
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  @PostMapping("/subscriptions")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void subscribe(@Valid @RequestBody SavePushSubscriptionRequest request) {
    service.subscribe(currentAccountId(), request);
  }

  @DeleteMapping("/subscriptions")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void unsubscribe(@Valid @RequestBody DeletePushSubscriptionRequest request) {
    service.unsubscribe(currentAccountId(), request.endpoint());
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
