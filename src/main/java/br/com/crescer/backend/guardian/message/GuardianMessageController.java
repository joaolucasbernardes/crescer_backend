package br.com.crescer.backend.guardian.message;

import br.com.crescer.backend.message.dto.CreateMessageRequest;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.message.dto.UnreadCountResponse;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.storage.ObjectStorage.StoredObject;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Conversa segura com o consultório pelo app da família (RN-16). Restrito ao responsável e, dentro
 * disso, à criança vinculada: cada acesso passa pelo {@code GuardianAccessGuard} no serviço, antes
 * de tocar em qualquer dado (P-06/IDOR). Canal assíncrono — não é teleconsulta (claude.md §8).
 */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/messages")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianMessageController {

  private final GuardianMessageService service;

  public GuardianMessageController(GuardianMessageService service) {
    this.service = service;
  }

  @GetMapping
  public List<MessageResponse> thread(@PathVariable UUID patientId) {
    return service.thread(currentAccountId(), patientId);
  }

  @PostMapping
  public ResponseEntity<MessageResponse> post(
      @PathVariable UUID patientId, @Valid @RequestBody CreateMessageRequest request) {
    MessageResponse created = service.post(currentAccountId(), patientId, request.content());
    return ResponseEntity.created(
            URI.create("/api/v1/guardian/children/" + patientId + "/messages/" + created.id()))
        .body(created);
  }

  @GetMapping("/unread-count")
  public UnreadCountResponse unreadCount(@PathVariable UUID patientId) {
    return new UnreadCountResponse(service.unreadCount(currentAccountId(), patientId));
  }

  /** Imagem anexa de uma mensagem, servida pelo content-type real (PNG/JPEG). */
  @GetMapping("/{messageId}/image")
  public ResponseEntity<InputStreamResource> image(
      @PathVariable UUID patientId, @PathVariable UUID messageId) {
    StoredObject object = service.image(currentAccountId(), patientId, messageId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(object.contentType()))
        .contentLength(object.size())
        .body(new InputStreamResource(object.content()));
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
