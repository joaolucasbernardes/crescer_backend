package br.com.crescer.backend.guardian.message;

import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.message.Message;
import br.com.crescer.backend.message.MessageMapper;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Conversa segura do lado do responsável (RN-16). Diferente do fluxo do médico, o token do
 * responsável não carrega clínica: a autorização é por vínculo, sempre checada no {@link
 * GuardianAccessGuard} antes de qualquer acesso à criança (P-06/IDOR). A clínica da mensagem é a da
 * própria criança.
 */
@Service
public class GuardianMessageService {

  private final MessageRepository messages;
  private final PatientRepository patients;
  private final GuardianRepository guardians;
  private final GuardianAccessGuard guard;
  private final ObjectStorage storage;
  private final TelemedicineSessionRepository sessions;

  public GuardianMessageService(
      MessageRepository messages,
      PatientRepository patients,
      GuardianRepository guardians,
      GuardianAccessGuard guard,
      ObjectStorage storage,
      TelemedicineSessionRepository sessions) {
    this.messages = messages;
    this.patients = patients;
    this.guardians = guardians;
    this.guard = guard;
    this.storage = storage;
    this.sessions = sessions;
  }

  /** Envia uma mensagem do responsável para o prontuário da criança vinculada. */
  @Transactional
  public MessageResponse post(UUID accountId, UUID patientId, String content) {
    UUID guardianId = guard.requireLinkedGuardian(accountId, patientId);
    Patient patient = patients.findById(patientId).orElseThrow(GuardianMessageService::notFound);
    Guardian author = guardians.findById(guardianId).orElseThrow(GuardianMessageService::notFound);
    Message message = new Message(patient, author, content);
    // Enviada durante a teleconsulta ao vivo? Carimba a sessão para sinalizar o trecho depois.
    sessions.findLiveByPatient(patientId).ifPresent(message::attachToSession);
    return MessageMapper.toResponse(messages.save(message));
  }

  /** Abre a conversa e marca como lidas as mensagens da equipe (recibo de leitura). */
  @Transactional
  public List<MessageResponse> thread(UUID accountId, UUID patientId) {
    guard.requireLinkedPatient(accountId, patientId);
    messages.markClinicMessagesReadByGuardian(patientId, Instant.now());
    return messages.findThreadByPatient(patientId).stream().map(MessageMapper::toResponse).toList();
  }

  /** Quantas mensagens da equipe o responsável ainda não leu, para o badge do app da família. */
  @Transactional(readOnly = true)
  public long unreadCount(UUID accountId, UUID patientId) {
    guard.requireLinkedPatient(accountId, patientId);
    return messages.countUnreadByGuardian(patientId);
  }

  /** Conteúdo da imagem de uma mensagem da criança vinculada, para o app exibir no chat. */
  @Transactional(readOnly = true)
  public ObjectStorage.StoredObject image(UUID accountId, UUID patientId, UUID messageId) {
    guard.requireLinkedPatient(accountId, patientId);
    Message message =
        messages
            .findScopedByPatient(messageId, patientId)
            .orElseThrow(GuardianMessageService::notFound);
    if (!message.hasImage()) {
      throw notFound();
    }
    return storage.get(message.getImageStorageKey());
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Criança não encontrada.");
  }
}
