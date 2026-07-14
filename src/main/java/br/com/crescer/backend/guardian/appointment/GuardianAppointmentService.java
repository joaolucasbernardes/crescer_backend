package br.com.crescer.backend.guardian.appointment;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentMapper;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.message.Message;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Agenda da criança vista pelo responsável (app da família). Como no fluxo do responsável o token
 * não carrega clínica, a autorização é por vínculo — sempre checada no {@link GuardianAccessGuard}
 * antes de tocar em qualquer dado (P-06/IDOR). Quem agenda é a clínica; o responsável fecha o ciclo
 * confirmando presença ou pedindo remarcação.
 */
@Service
public class GuardianAppointmentService {

  // O texto do pedido carrega a data/hora da consulta; o produto atende clínicas no Brasil.
  private static final ZoneId CLINIC_ZONE = ZoneId.of("America/Sao_Paulo");
  private static final DateTimeFormatter WHEN =
      DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

  private final AppointmentRepository appointments;
  private final TelemedicineSessionRepository sessions;
  private final GuardianAccessGuard guard;
  private final GuardianRepository guardians;
  private final MessageRepository messages;

  public GuardianAppointmentService(
      AppointmentRepository appointments,
      TelemedicineSessionRepository sessions,
      GuardianAccessGuard guard,
      GuardianRepository guardians,
      MessageRepository messages) {
    this.appointments = appointments;
    this.sessions = sessions;
    this.guard = guard;
    this.guardians = guardians;
    this.messages = messages;
  }

  @Transactional(readOnly = true)
  public List<AppointmentResponse> list(UUID accountId, UUID patientId) {
    guard.requireLinkedPatient(accountId, patientId);
    List<Appointment> list = appointments.findByPatient(patientId);
    List<UUID> ids = list.stream().map(Appointment::getId).toList();
    Map<UUID, TelemedicineStatus> statusByAppointment =
        sessions.findByAppointmentIds(ids).stream()
            .collect(
                Collectors.toMap(s -> s.getAppointment().getId(), TelemedicineSession::getStatus));
    return list.stream()
        .map(a -> AppointmentMapper.toResponse(a, statusByAppointment.get(a.getId())))
        .toList();
  }

  /** Confirma a presença na consulta agendada da criança vinculada. */
  @Transactional
  public AppointmentResponse confirm(UUID accountId, UUID patientId, UUID appointmentId) {
    guard.requireLinkedPatient(accountId, patientId);
    Appointment appointment = requireAppointment(patientId, appointmentId);
    try {
      appointment.confirm();
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    return AppointmentMapper.toResponse(
        appointment,
        sessions
            .findByAppointmentId(appointmentId)
            .map(TelemedicineSession::getStatus)
            .orElse(null));
  }

  /**
   * Pedido de remarcação: não mexe na agenda — vira uma mensagem do responsável na conversa com o
   * consultório (fica no prontuário, RN-16) e acende o aviso de não lida no painel. Quem remarca de
   * fato é a clínica.
   */
  @Transactional
  public void requestReschedule(UUID accountId, UUID patientId, UUID appointmentId, String note) {
    UUID guardianId = guard.requireLinkedGuardian(accountId, patientId);
    Appointment appointment = requireAppointment(patientId, appointmentId);
    Guardian author = guardians.findById(guardianId).orElseThrow(() -> notFound());
    String when = WHEN.format(appointment.getScheduledAt().atZone(CLINIC_ZONE));
    String content = "Pedido de remarcação da consulta de " + when + ".";
    if (note != null && !note.isBlank()) {
      content += " Motivo: " + note.trim();
    }
    messages.save(new Message(appointment.getPatient(), author, content));
  }

  private Appointment requireAppointment(UUID patientId, UUID appointmentId) {
    return appointments.findScoped(patientId, appointmentId).orElseThrow(() -> notFound());
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Agendamento não encontrado.");
  }
}
