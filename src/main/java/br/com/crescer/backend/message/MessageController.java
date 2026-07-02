package br.com.crescer.backend.message;

import br.com.crescer.backend.message.dto.CreateMessageRequest;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.message.dto.UnreadCountResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

  @GetMapping
  public List<MessageResponse> list(@PathVariable UUID patientId) {
    return service.list(patientId);
  }

  @GetMapping("/unread-count")
  public UnreadCountResponse unreadCount(@PathVariable UUID patientId) {
    return new UnreadCountResponse(service.unreadCount(patientId));
  }
}
