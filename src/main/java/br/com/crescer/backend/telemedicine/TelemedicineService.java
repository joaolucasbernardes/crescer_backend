package br.com.crescer.backend.telemedicine;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.telemedicine.dto.TelemedicineJoinResponse;
import br.com.crescer.backend.telemedicine.dto.TelemedicineSessionResponse;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lado do médico da teleconsulta: iniciar a sala (é o que a "abre" para o responsável), encerrar e
 * consultar a situação. Só o médico responsável pela consulta (ou um ADMIN) pode iniciar/encerrar —
 * ele é o anfitrião. Só para quem alcança o paciente: clínica e, para o médico, o vínculo (P-06).
 */
@Service
public class TelemedicineService {

  private final AppointmentRepository appointments;
  private final PatientAccessService patientAccess;
  private final TelemedicineSessionRepository sessions;
  private final UserRepository users;
  private final TelemedicineTokenService tokens;
  private final TelemedicineProperties props;

  public TelemedicineService(
      AppointmentRepository appointments,
      PatientAccessService patientAccess,
      TelemedicineSessionRepository sessions,
      UserRepository users,
      TelemedicineTokenService tokens,
      TelemedicineProperties props) {
    this.appointments = appointments;
    this.patientAccess = patientAccess;
    this.sessions = sessions;
    this.users = users;
    this.tokens = tokens;
    this.props = props;
  }

  /** O médico entra e abre a sala (WAITING → LIVE); devolve as credenciais de acesso à sala. */
  @Transactional
  public TelemedicineJoinResponse doctorJoin(UUID patientId, UUID appointmentId, UUID actorUserId) {
    Appointment appointment = scopedTelemedicine(patientId, appointmentId);
    TelemedicineSession session = sessionOf(appointmentId);
    User actor = actor(actorUserId);
    authorizeHost(appointment, actor);
    requireWithinWindow(appointment.getScheduledAt());
    try {
      session.start(actor, Instant.now());
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    String identity = "doctor-" + actor.getId();
    return new TelemedicineJoinResponse(
        tokens.serverUrl(),
        tokens.mint(identity, actor.getName(), session.getRoomName()),
        session.getRoomName(),
        identity);
  }

  /** O médico encerra a teleconsulta (LIVE → ENDED) e conclui a consulta, se ainda ativa. */
  @Transactional
  public TelemedicineSessionResponse end(UUID patientId, UUID appointmentId, UUID actorUserId) {
    Appointment appointment = scopedTelemedicine(patientId, appointmentId);
    TelemedicineSession session = sessionOf(appointmentId);
    authorizeHost(appointment, actor(actorUserId));
    try {
      session.end(Instant.now());
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    if (appointment.getStatus() == AppointmentStatus.SCHEDULED
        || appointment.getStatus() == AppointmentStatus.CONFIRMED) {
      appointment.complete();
    }
    return toResponse(appointment, session);
  }

  @Transactional(readOnly = true)
  public TelemedicineSessionResponse status(UUID patientId, UUID appointmentId) {
    Appointment appointment = scopedTelemedicine(patientId, appointmentId);
    return toResponse(appointment, sessionOf(appointmentId));
  }

  private Appointment scopedTelemedicine(UUID patientId, UUID appointmentId) {
    patientAccess.requireAccessible(patientId);
    Appointment appointment =
        appointments
            .findScoped(patientId, appointmentId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Agendamento não encontrado."));
    if (appointment.getModality() != AppointmentModality.TELEMEDICINE) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Este agendamento não é de telemedicina.");
    }
    return appointment;
  }

  private TelemedicineSession sessionOf(UUID appointmentId) {
    return sessions
        .findByAppointmentId(appointmentId)
        .orElseThrow(
            () ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Teleconsulta não encontrada."));
  }

  private User actor(UUID actorUserId) {
    return users
        .findById(actorUserId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }

  /** Anfitrião: só o médico responsável pela consulta ou um ADMIN abre/encerra a sala. */
  private static void authorizeHost(Appointment appointment, User actor) {
    boolean admin = actor.getRoles().contains(Role.ADMIN);
    boolean assigned =
        appointment.getProfessional() != null
            && appointment.getProfessional().getId().equals(actor.getId());
    if (!admin && !assigned) {
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Apenas o médico responsável pode iniciar esta teleconsulta.");
    }
  }

  private void requireWithinWindow(Instant scheduledAt) {
    Instant now = Instant.now();
    if (now.isBefore(scheduledAt.minus(props.getJoinBefore()))
        || now.isAfter(scheduledAt.plus(props.getJoinAfter()))) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Fora do horário da teleconsulta.");
    }
  }

  private static TelemedicineSessionResponse toResponse(Appointment a, TelemedicineSession s) {
    return new TelemedicineSessionResponse(
        s.getStatus(), a.getScheduledAt(), s.getStartedAt(), s.getEndedAt());
  }
}
