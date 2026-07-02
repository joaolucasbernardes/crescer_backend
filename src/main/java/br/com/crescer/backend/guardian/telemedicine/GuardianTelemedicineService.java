package br.com.crescer.backend.guardian.telemedicine;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineTokenService;
import br.com.crescer.backend.telemedicine.dto.TelemedicineJoinResponse;
import br.com.crescer.backend.telemedicine.dto.TelemedicineSessionResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lado do responsável da teleconsulta: acompanhar a situação da sala (tela de espera, em polling) e
 * entrar quando o médico abrir. A autorização é por vínculo (P-06/IDOR) — sempre via {@link
 * GuardianAccessGuard} — e a entrada só emite token quando a sala está {@code LIVE} (é o que segura
 * o responsável esperando). O TCLE é registrado antes do primeiro acesso (LGPD/§8).
 */
@Service
public class GuardianTelemedicineService {

  private final AppointmentRepository appointments;
  private final TelemedicineSessionRepository sessions;
  private final GuardianRepository guardians;
  private final GuardianAccessGuard guard;
  private final TelemedicineTokenService tokens;

  public GuardianTelemedicineService(
      AppointmentRepository appointments,
      TelemedicineSessionRepository sessions,
      GuardianRepository guardians,
      GuardianAccessGuard guard,
      TelemedicineTokenService tokens) {
    this.appointments = appointments;
    this.sessions = sessions;
    this.guardians = guardians;
    this.guard = guard;
    this.tokens = tokens;
  }

  /** Situação da sala para a tela de espera (polling); não abre nada. */
  @Transactional(readOnly = true)
  public TelemedicineSessionResponse status(UUID accountId, UUID patientId, UUID appointmentId) {
    guard.requireLinkedPatient(accountId, patientId);
    Appointment appointment = childAppointment(patientId, appointmentId);
    TelemedicineSession session = sessionOf(appointmentId);
    return new TelemedicineSessionResponse(
        session.getStatus(),
        appointment.getScheduledAt(),
        session.getStartedAt(),
        session.getEndedAt());
  }

  /**
   * Entra na teleconsulta. Só emite token com a sala já {@code LIVE} (médico presente); antes disso
   * responde 409 e o app mantém a tela de espera. Registra o TCLE na primeira entrada.
   */
  @Transactional
  public TelemedicineJoinResponse join(
      UUID accountId, UUID patientId, UUID appointmentId, String consentTermVersion) {
    UUID guardianId = guard.requireLinkedGuardian(accountId, patientId);
    childAppointment(patientId, appointmentId);
    TelemedicineSession session = sessionOf(appointmentId);

    session.recordConsent(consentTermVersion, Instant.now());
    try {
      session.guardianJoins(Instant.now());
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }

    Guardian guardian =
        guardians
            .findById(guardianId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Conta sem acesso."));
    String identity = "guardian-" + guardianId;
    return new TelemedicineJoinResponse(
        tokens.serverUrl(),
        tokens.mint(identity, guardian.getFullName(), session.getRoomName()),
        session.getRoomName(),
        identity);
  }

  /** Garante que o agendamento é mesmo da criança vinculada (fecha o IDOR por appointmentId). */
  private Appointment childAppointment(UUID patientId, UUID appointmentId) {
    Appointment appointment =
        appointments
            .findById(appointmentId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Consulta não encontrada."));
    if (!appointment.getPatient().getId().equals(patientId)) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Consulta não encontrada.");
    }
    return appointment;
  }

  private TelemedicineSession sessionOf(UUID appointmentId) {
    return sessions
        .findByAppointmentId(appointmentId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Consulta não encontrada."));
  }
}
