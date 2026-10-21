package br.com.crescer.backend.attachment;

import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.tenant.TenantContext;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Anexos clínicos de um paciente: valida o upload (tipo real, tamanho e extensão), guarda o arquivo
 * no storage S3-compatível fora da raiz web (A05) e persiste os metadados. Tudo escopado pela
 * clínica e, para o médico, pelo vínculo com o paciente (P-06).
 */
@Service
public class AttachmentService {

  private static final long MB = 1024L * 1024;
  private static final long DOCUMENT_MAX_BYTES = 10 * MB;
  private static final long VIDEO_MAX_BYTES = 100 * MB;

  /** Bytes iniciais lidos para conferir a assinatura (o maior offset usado é 12). */
  private static final int HEADER_BYTES = 16;

  /**
   * Tipos aceitos: extensão canônica, teto de tamanho e a assinatura do conteúdo real. Vídeo tem
   * teto próprio (gravação curta de celular, ex.: crise, padrão respiratório, marcha).
   */
  private static final Map<String, AllowedType> ALLOWED_TYPES =
      Map.of(
          "application/pdf",
          new AllowedType(".pdf", DOCUMENT_MAX_BYTES, c -> startsWith(c, 0, '%', 'P', 'D', 'F')),
          "image/png",
          new AllowedType(".png", DOCUMENT_MAX_BYTES, c -> startsWith(c, 0, 0x89, 'P', 'N', 'G')),
          "image/jpeg",
          new AllowedType(".jpg", DOCUMENT_MAX_BYTES, c -> startsWith(c, 0, 0xFF, 0xD8, 0xFF)),
          "image/webp",
          new AllowedType(
              ".webp",
              DOCUMENT_MAX_BYTES,
              c -> startsWith(c, 0, 'R', 'I', 'F', 'F') && startsWith(c, 8, 'W', 'E', 'B', 'P')),
          // MP4 e MOV (iPhone) são contêineres ISO BMFF: a caixa "ftyp" vem no byte 4.
          "video/mp4",
          new AllowedType(".mp4", VIDEO_MAX_BYTES, c -> startsWith(c, 4, 'f', 't', 'y', 'p')),
          "video/quicktime",
          new AllowedType(".mov", VIDEO_MAX_BYTES, c -> startsWith(c, 4, 'f', 't', 'y', 'p')),
          "video/webm",
          new AllowedType(".webm", VIDEO_MAX_BYTES, c -> startsWith(c, 0, 0x1A, 0x45, 0xDF, 0xA3)));

  private record AllowedType(String extension, long maxBytes, Predicate<byte[]> signature) {}

  private final AttachmentRepository attachments;
  private final PatientAccessService patientAccess;
  private final ClinicRepository clinics;
  private final ObjectStorage storage;

  public AttachmentService(
      AttachmentRepository attachments,
      PatientAccessService patientAccess,
      ClinicRepository clinics,
      ObjectStorage storage) {
    this.attachments = attachments;
    this.patientAccess = patientAccess;
    this.clinics = clinics;
    this.storage = storage;
  }

  @Transactional
  public AttachmentResponse upload(UUID patientId, MultipartFile file, UUID uploaderId) {
    Patient patient = scopedPatient(patientId);
    String contentType = validate(file);

    UUID clinicId = currentClinicId();
    String key =
        clinicId
            + "/"
            + patientId
            + "/"
            + UUID.randomUUID()
            + ALLOWED_TYPES.get(contentType).extension();
    // Em stream: o multipart já está em disco; um vídeo não passa inteiro pela memória.
    try (InputStream content = file.getInputStream()) {
      storage.put(key, content, file.getSize(), contentType);
    } catch (IOException e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Não foi possível ler o arquivo.", e);
    }

    Clinic clinic = clinics.getReferenceById(clinicId);
    Attachment attachment =
        new Attachment(
            clinic,
            patient,
            sanitizeName(file.getOriginalFilename()),
            contentType,
            file.getSize(),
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

  /**
   * Confere arquivo vazio, tipo declarado, teto de tamanho do tipo e o tipo real (assinatura nos
   * primeiros bytes); devolve o content-type aceito.
   */
  private String validate(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Arquivo vazio.");
    }
    String declared = file.getContentType();
    AllowedType type = declared == null ? null : ALLOWED_TYPES.get(declared);
    if (type == null) {
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE,
          "Tipo de arquivo não permitido. Aceitos: PDF, imagens (PNG, JPEG, WebP) e vídeos"
              + " (MP4, MOV, WebM).");
    }
    if (file.getSize() > type.maxBytes()) {
      throw new ResponseStatusException(
          HttpStatus.CONTENT_TOO_LARGE,
          "Arquivo excede o tamanho máximo de " + type.maxBytes() / MB + " MB para este tipo.");
    }
    if (!type.signature().test(readHeader(file))) {
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE,
          "O conteúdo do arquivo não corresponde ao tipo informado.");
    }
    return declared;
  }

  private static byte[] readHeader(MultipartFile file) {
    try (InputStream in = file.getInputStream()) {
      return in.readNBytes(HEADER_BYTES);
    } catch (IOException e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Não foi possível ler o arquivo.", e);
    }
  }

  /** O conteúdo traz a assinatura dada a partir do offset (tipo real, independente da extensão). */
  private static boolean startsWith(byte[] content, int offset, int... signature) {
    if (content.length < offset + signature.length) {
      return false;
    }
    for (int i = 0; i < signature.length; i++) {
      if ((content[offset + i] & 0xFF) != signature[i]) {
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

  /**
   * Paciente acessível ao ator (P-06): gestão vê a clínica toda; o médico, só os vinculados a ele.
   * Fora do escopo é 404, sem revelar que o registro existe.
   */
  private Patient scopedPatient(UUID patientId) {
    return patientAccess.requireAccessible(patientId);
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
