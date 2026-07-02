package br.com.crescer.backend.message;

import br.com.crescer.backend.message.dto.CreateMessageRequest;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.message.dto.UnreadCountResponse;
import br.com.crescer.backend.storage.ObjectStorage.StoredObject;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Mensagens seguras do prontuário de um paciente (RN-16). Aninhado sob o paciente; restrito à
 * equipe da clínica (RN-18) e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/messages")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class MessageController {

  private final MessageService service;

  public MessageController(MessageService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<MessageResponse> post(
      @PathVariable UUID patientId,
      @Valid @RequestBody CreateMessageRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    MessageResponse created =
        service.post(patientId, request.content(), UUID.fromString(jwt.getSubject()));
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/messages/" + created.id()))
        .body(created);
  }

  @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<MessageResponse> postImage(
      @PathVariable UUID patientId,
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "caption", required = false) String caption,
      @AuthenticationPrincipal Jwt jwt) {
    MessageResponse created =
        service.postImage(patientId, file, caption, UUID.fromString(jwt.getSubject()));
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/messages/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<MessageResponse> list(@PathVariable UUID patientId) {
    return service.list(patientId);
  }

  /** Imagem anexa de uma mensagem, servida pelo content-type real (PNG/JPEG). */
  @GetMapping("/{messageId}/image")
  public ResponseEntity<InputStreamResource> image(
      @PathVariable UUID patientId, @PathVariable UUID messageId) {
    StoredObject object = service.imageOf(patientId, messageId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(object.contentType()))
        .contentLength(object.size())
        .body(new InputStreamResource(object.content()));
  }

  @GetMapping("/unread-count")
  public UnreadCountResponse unreadCount(@PathVariable UUID patientId) {
    return new UnreadCountResponse(service.unreadCount(patientId));
  }
}
