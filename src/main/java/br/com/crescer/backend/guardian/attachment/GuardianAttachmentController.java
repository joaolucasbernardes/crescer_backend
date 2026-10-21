package br.com.crescer.backend.guardian.attachment;

import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.guardian.attachment.GuardianAttachmentService.Download;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.storage.ObjectStorage.StoredObject;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Anexos da criança no app da família (RN-16): listar e baixar receitas, laudos e exames que o
 * consultório compartilhou. Somente leitura — não há upload nem remoção pelo responsável. Todo
 * acesso passa pelo vínculo (P-06) no serviço.
 */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/attachments")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianAttachmentController {

  private final GuardianAttachmentService service;

  public GuardianAttachmentController(GuardianAttachmentService service) {
    this.service = service;
  }

  @GetMapping
  public List<AttachmentResponse> list(@PathVariable UUID patientId) {
    return service.list(currentAccountId(), patientId);
  }

  @GetMapping("/{attachmentId}/content")
  public ResponseEntity<InputStreamResource> download(
      @PathVariable UUID patientId, @PathVariable UUID attachmentId) {
    Download download = service.download(currentAccountId(), patientId, attachmentId);
    StoredObject object = download.object();
    // Sempre como anexo (attachment), nunca inline — evita renderização ativa no navegador (A05).
    // Nome em UTF-8 (RFC 6266): filename* com acentos íntegros e filename ASCII como alternativa.
    ContentDisposition disposition =
        ContentDisposition.attachment()
            .filename(download.fileName(), StandardCharsets.UTF_8)
            .build();
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .contentType(MediaType.parseMediaType(object.contentType()))
        .contentLength(object.size())
        .body(new InputStreamResource(object.content()));
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
