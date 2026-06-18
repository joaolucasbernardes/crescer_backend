package br.com.crescer.backend.attachment;

import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.tenant.TenantContext;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Anexos clínicos de um paciente: valida o upload (tipo real, tamanho e extensão), guarda o arquivo
 * no storage S3-compatível fora da raiz web (A05) e persiste os metadados. Tudo escopado pela
 * clínica do paciente (P-06).
 */
@Service
public class AttachmentService {

  /**
   * Teto de tamanho por arquivo (10 MB). O multipart do servidor também limita, em defesa dupla.
   */
  private static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;

  /** Tipos aceitos e a extensão canônica de cada um. */
  private static final Map<String, String> ALLOWED_TYPES =
      Map.of("application/pdf", ".pdf", "image/png", ".png", "image/jpeg", ".jpg");

  private final AttachmentRepository attachments;
  private final PatientRepository patients;
  private final ClinicRepository clinics;
  private final ObjectStorage storage;

  public AttachmentService(
      AttachmentRepository attachments,
      PatientRepository patients,
      ClinicRepository clinics,
      ObjectStorage storage) {
    this.attachments = attachments;
    this.patients = patients;
    this.clinics = clinics;
    this.storage = storage;
  }

  @Transactional
  public AttachmentResponse upload(UUID patientId, MultipartFile file, UUID uploaderId) {
    Patient patient = scopedPatient(patientId);
    byte[] content = read(file);
    String contentType = validate(file, content);

    UUID clinicId = currentClinicId();
    String key =
        clinicId + "/" + patientId + "/" + UUID.randomUUID() + ALLOWED_TYPES.get(contentType);
    storage.put(key, content, contentType);

    Clinic clinic = clinics.getReferenceById(clinicId);
    Attachment attachment =
        new Attachment(
            clinic,
            patient,
            sanitizeName(file.getOriginalFilename()),
            contentType,
            content.length,
            key,
            uploaderId);
    return toResponse(attachments.save(attachment));
  }

  @Transactional(readOnly = true)
  public List<AttachmentResponse> list(UUID patientId) {
    scopedPatient(patientId);
    return attachments.findByPatient(patientId).stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public Download download(UUID patientId, UUID attachmentId) {
    scopedPatient(patientId);
    Attachment attachment = scopedAttachment(patientId, attachmentId);
    ObjectStorage.StoredObject object = storage.get(attachment.getStorageKey());
    return new Download(attachment.getFileName(), object);
  }

  @Transactional
  public void delete(UUID patientId, UUID attachmentId) {
    scopedPatient(patientId);
    Attachment attachment = scopedAttachment(patientId, attachmentId);
    storage.delete(attachment.getStorageKey());
    attachments.delete(attachment);
  }

  /** Arquivo recuperado para download: o nome original e o objeto do storage. */
  public record Download(String fileName, ObjectStorage.StoredObject object) {}

  private byte[] read(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Arquivo vazio.");
    }
    try {
      return file.getBytes();
    } catch (IOException e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Não foi possível ler o arquivo.", e);
    }
  }

  /** Confere tamanho, tipo declarado e o tipo real (magic bytes); devolve o content-type aceito. */
  private String validate(MultipartFile file, byte[] content) {
    if (content.length > MAX_SIZE_BYTES) {
      throw new ResponseStatusException(
          HttpStatus.PAYLOAD_TOO_LARGE, "Arquivo excede o tamanho máximo de 10 MB.");
    }
    String declared = file.getContentType();
    if (declared == null || !ALLOWED_TYPES.containsKey(declared)) {
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE,
          "Tipo de arquivo não permitido. Aceitos: PDF, PNG, JPEG.");
    }
    if (!matchesMagicBytes(declared, content)) {
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE,
          "O conteúdo do arquivo não corresponde ao tipo informado.");
    }
    return declared;
  }

  /** Verificação do tipo real pela assinatura do arquivo, independente da extensão informada. */
  private static boolean matchesMagicBytes(String contentType, byte[] c) {
    return switch (contentType) {
      case "application/pdf" -> startsWith(c, 0x25, 0x50, 0x44, 0x46); // %PDF
      case "image/png" -> startsWith(c, 0x89, 0x50, 0x4E, 0x47); // \x89PNG
      case "image/jpeg" -> startsWith(c, 0xFF, 0xD8, 0xFF); // JPEG SOI
      default -> false;
    };
  }

  private static boolean startsWith(byte[] content, int... signature) {
    if (content.length < signature.length) {
      return false;
    }
    for (int i = 0; i < signature.length; i++) {
      if ((content[i] & 0xFF) != signature[i]) {
        return false;
      }
    }
    return true;
  }

  /** Remove diretórios do nome enviado, evitando path traversal no nome exibido. */
  private static String sanitizeName(String original) {
    if (original == null || original.isBlank()) {
      return "anexo";
    }
    String name = original.replace("\\", "/");
    name = name.substring(name.lastIndexOf('/') + 1);
    return name.length() > 255 ? name.substring(name.length() - 255) : name;
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private Attachment scopedAttachment(UUID patientId, UUID attachmentId) {
    return attachments
        .findScoped(patientId, attachmentId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Anexo não encontrado."));
  }

  private AttachmentResponse toResponse(Attachment a) {
    return new AttachmentResponse(
        a.getId(),
        a.getFileName(),
        a.getContentType(),
        a.getSizeBytes(),
        a.getUploadedBy(),
        a.getCreatedAt());
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
