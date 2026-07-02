package br.com.crescer.backend.guardian.appointment;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentMapper;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Agenda da criança vista pelo responsável (app da família). Como no fluxo do responsável o token
 * não carrega clínica, a autorização é por vínculo — sempre checada no {@link GuardianAccessGuard}
 * antes de tocar em qualquer dado (P-06/IDOR). Só leitura: quem agenda é a clínica.
 */
@Service
public class GuardianAppointmentService {

  private final AppointmentRepository appointments;
  private final TelemedicineSessionRepository sessions;
  private final GuardianAccessGuard guard;

  public GuardianAppointmentService(
      AppointmentRepository appointments,
      TelemedicineSessionRepository sessions,
      GuardianAccessGuard guard) {
    this.appointments = appointments;
    this.sessions = sessions;
    this.guard = guard;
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
}
