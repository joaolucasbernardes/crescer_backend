package br.com.crescer.backend.message;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Mensagens seguras no prontuário de um paciente (RN-16), escopadas por clínica (P-06). */
@Service
public class MessageService {

  private final MessageRepository messages;
  private final PatientRepository patients;
  private final ClinicRepository clinics;
  private final UserRepository users;

  public MessageService(
      MessageRepository messages,
      PatientRepository patients,
      ClinicRepository clinics,
      UserRepository users) {
    this.messages = messages;
    this.patients = patients;
    this.clinics = clinics;
    this.users = users;
  }

  @Transactional
  public MessageResponse post(UUID patientId, String content, UUID authorId) {
    Patient patient = scopedPatient(patientId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Message message =
        messages.save(new Message(clinic, patient, users.getReferenceById(authorId), content));
    return MessageMapper.toResponse(message);
  }

  /** Abre a conversa e marca como lidas as mensagens do responsável (recibo de leitura). */
  @Transactional
  public List<MessageResponse> list(UUID patientId) {
    scopedPatient(patientId);
    messages.markGuardianMessagesReadByClinic(patientId, Instant.now());
    return messages.findThreadByPatient(patientId).stream().map(MessageMapper::toResponse).toList();
  }

  /** Quantas mensagens do responsável a equipe ainda não leu, para o badge do prontuário. */
  @Transactional(readOnly = true)
  public long unreadCount(UUID patientId) {
    scopedPatient(patientId);
    return messages.countUnreadByClinic(patientId);
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
