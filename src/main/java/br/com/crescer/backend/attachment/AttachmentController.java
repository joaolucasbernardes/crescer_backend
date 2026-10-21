package br.com.crescer.backend.attachment;

import br.com.crescer.backend.attachment.AttachmentService.Download;
import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.storage.ObjectStorage.StoredObject;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Anexos clínicos de um paciente: upload, listagem, download e remoção. Aninhado sob o paciente;
 * restrito à equipe da clínica (RN-18) e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/attachments")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class AttachmentController {

  private final AttachmentService service;

  public AttachmentController(AttachmentService service) {
    this.service = service;
  }

  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<AttachmentResponse> upload(
      @PathVariable UUID patientId,
      @RequestParam("file") MultipartFile file,
      @AuthenticationPrincipal Jwt jwt) {
    AttachmentResponse created = service.upload(patientId, file, UUID.fromString(jwt.getSubject()));
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/attachments/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<AttachmentResponse> list(@PathVariable UUID patientId) {
    return service.list(patientId);
  }

  @GetMapping("/{attachmentId}/content")
  public ResponseEntity<InputStreamResource> download(
      @PathVariable UUID patientId, @PathVariable UUID attachmentId) {
    Download download = service.download(patientId, attachmentId);
    StoredObject object = download.object();
    // Sempre como anexo (attachment), nunca inline — evita renderização ativa no navegador.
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

  @DeleteMapping("/{attachmentId}")
  public ResponseEntity<Void> delete(
      @PathVariable UUID patientId, @PathVariable UUID attachmentId) {
    service.delete(patientId, attachmentId);
    return ResponseEntity.noContent().build();
  }
}
