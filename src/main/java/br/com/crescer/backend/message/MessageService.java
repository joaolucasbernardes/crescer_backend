package br.com.crescer.backend.message;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.UserRepository;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Mensagens seguras no prontuário de um paciente (RN-16), escopadas por clínica e vínculo (P-06).
 */
@Service
public class MessageService {

  /** Imagem no chat tem teto próprio (menor que o de anexos): é foto de conversa, não exame. */
  private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

  /** Só imagem no chat; a extensão canônica de cada tipo aceito. */
  private static final Map<String, String> ALLOWED_IMAGE =
      Map.of("image/png", ".png", "image/jpeg", ".jpg");

  private final MessageRepository messages;
  private final PatientAccessService patientAccess;
  private final ClinicRepository clinics;
  private final UserRepository users;
  private final ObjectStorage storage;
  private final TelemedicineSessionRepository sessions;

  public MessageService(
      MessageRepository messages,
      PatientAccessService patientAccess,
      ClinicRepository clinics,
      UserRepository users,
      ObjectStorage storage,
      TelemedicineSessionRepository sessions) {
    this.messages = messages;
    this.patientAccess = patientAccess;
    this.clinics = clinics;
    this.users = users;
    this.storage = storage;
    this.sessions = sessions;
  }

  @Transactional
  public MessageResponse post(UUID patientId, String content, UUID authorId) {
    Patient patient = scopedPatient(patientId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Message message = new Message(clinic, patient, users.getReferenceById(authorId), content);
    tagIfLive(message, patientId);
    return MessageMapper.toResponse(messages.save(message));
  }

  /** Se há uma teleconsulta ao vivo do paciente, carimba a mensagem com ela (RN-16/§8). */
  private void tagIfLive(Message message, UUID patientId) {
    sessions.findLiveByPatient(patientId).ifPresent(message::attachToSession);
  }

  /** Envia uma imagem (PNG/JPEG) com legenda opcional; guarda o binário fora da raiz web (A05). */
  @Transactional
  public MessageResponse postImage(
      UUID patientId, MultipartFile file, String caption, UUID authorId) {
    Patient patient = scopedPatient(patientId);
    byte[] bytes = read(file);
    String contentType = validateImage(file, bytes);
    UUID clinicId = currentClinicId();

    String key =
        clinicId
            + "/"
            + patientId
            + "/messages/"
            + UUID.randomUUID()
            + ALLOWED_IMAGE.get(contentType);
    storage.put(key, bytes, contentType);

    Clinic clinic = clinics.getReferenceById(clinicId);
    String text = (caption == null || caption.isBlank()) ? null : caption.trim();
    Message message =
        new Message(
            clinic,
            patient,
            users.getReferenceById(authorId),
            text,
            key,
            contentType,
            bytes.length);
    tagIfLive(message, patientId);
    return MessageMapper.toResponse(messages.save(message));
  }

  /** Conteúdo da imagem de uma mensagem, para o cliente exibir. Escopado pelo paciente (P-06). */
  @Transactional(readOnly = true)
  public ObjectStorage.StoredObject imageOf(UUID patientId, UUID messageId) {
    scopedPatient(patientId);
    Message message =
        messages
            .findScopedByPatient(messageId, patientId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem não encontrada."));
    if (!message.hasImage()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem sem imagem.");
    }
    return storage.get(message.getImageStorageKey());
  }

  /** Abre a conversa e marca como lidas as mensagens do responsável (recibo de leitura). */
  @Transactional
  public List<MessageResponse> list(UUID patientId) {
    scopedPatient(patientId);
    messages.markGuardianMessagesReadByClinic(patientId, Instant.now());
    return messages.findThreadByPatient(patientId).stream().map(MessageMapper::toResponse).toList();
  }

  /**
   * A conversa inteira, sem efeito colateral — para a exportação do prontuário (RN-17). Exportar
   * não é ler: não marca nada como lido, e por isso roda numa transação somente leitura.
   */
  @Transactional(readOnly = true)
  public List<MessageResponse> history(UUID patientId) {
    scopedPatient(patientId);
    return messages.findThreadByPatient(patientId).stream().map(MessageMapper::toResponse).toList();
  }

  /** Quantas mensagens do responsável a equipe ainda não leu, para o badge do prontuário. */
  @Transactional(readOnly = true)
  public long unreadCount(UUID patientId) {
    scopedPatient(patientId);
    return messages.countUnreadByClinic(patientId);
  }

  private Patient scopedPatient(UUID patientId) {
    return patientAccess.requireAccessible(patientId);
  }

  private byte[] read(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Imagem vazia.");
    }
    try {
      return file.getBytes();
    } catch (IOException e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Não foi possível ler a imagem.", e);
    }
  }

  /** Confere tamanho, tipo declarado e o tipo real (magic bytes); devolve o content-type aceito. */
  private static String validateImage(MultipartFile file, byte[] content) {
    if (content.length > MAX_IMAGE_BYTES) {
      throw new ResponseStatusException(
          HttpStatus.PAYLOAD_TOO_LARGE, "A imagem excede o tamanho máximo de 5 MB.");
    }
    String declared = file.getContentType();
    if (declared == null || !ALLOWED_IMAGE.containsKey(declared)) {
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formato não permitido. Aceitos: PNG, JPEG.");
    }
    if (!matchesMagicBytes(declared, content)) {
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE,
          "O conteúdo do arquivo não corresponde ao tipo informado.");
    }
    return declared;
  }

  private static boolean matchesMagicBytes(String contentType, byte[] c) {
    return switch (contentType) {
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

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
