package br.com.crescer.backend.guardian.attachment;

import br.com.crescer.backend.attachment.Attachment;
import br.com.crescer.backend.attachment.AttachmentRepository;
import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.storage.ObjectStorage;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Anexos da criança para o app da família, <b>somente leitura</b> (RN-16): o consultório
 * disponibiliza receitas, laudos e exames; o responsável apenas visualiza e baixa, nunca envia. A
 * autorização é por vínculo (P-06/IDOR) — o token do responsável não carrega clínica, então o
 * escopo é o vínculo checado aqui, e um anexo de outra criança nunca é alcançado.
 */
@Service
public class GuardianAttachmentService {

  private final GuardianAccessGuard guard;
  private final AttachmentRepository attachments;
  private final ObjectStorage storage;

  public GuardianAttachmentService(
      GuardianAccessGuard guard, AttachmentRepository attachments, ObjectStorage storage) {
    this.guard = guard;
    this.attachments = attachments;
    this.storage = storage;
  }

  @Transactional(readOnly = true)
  public List<AttachmentResponse> list(UUID accountId, UUID patientId) {
    guard.requireLinkedPatient(accountId, patientId);
    return attachments.findByPatient(patientId).stream()
        .map(GuardianAttachmentService::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public Download download(UUID accountId, UUID patientId, UUID attachmentId) {
    guard.requireLinkedPatient(accountId, patientId);
    Attachment attachment =
        attachments
            .findScoped(patientId, attachmentId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Anexo não encontrado."));
    return new Download(attachment.getFileName(), storage.get(attachment.getStorageKey()));
  }

  /** Arquivo recuperado para download: o nome original e o objeto do storage. */
  public record Download(String fileName, ObjectStorage.StoredObject object) {}

  private static AttachmentResponse toResponse(Attachment a) {
    return new AttachmentResponse(
        a.getId(),
        a.getFileName(),
        a.getContentType(),
        a.getSizeBytes(),
        a.getUploadedBy(),
        a.getCreatedAt());
  }
}
