package br.com.crescer.backend.guardian.triage;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.triage.dto.SaveTriageRequest;
import br.com.crescer.backend.triage.AppointmentTriage;
import br.com.crescer.backend.triage.AppointmentTriageRepository;
import br.com.crescer.backend.triage.TriageMapper;
import br.com.crescer.backend.triage.dto.TriageResponse;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Triagem pré-consulta no app da família (RN-15). Autorização por vínculo, sempre checada no {@link
 * GuardianAccessGuard} antes de qualquer dado (P-06/IDOR). O preparo pode ser revisado até a
 * consulta — a última versão vale; consulta encerrada ou cancelada não recebe preparo.
 */
@Service
public class GuardianTriageService {

  private final AppointmentTriageRepository triages;
  private final AppointmentRepository appointments;
  private final GuardianRepository guardians;
  private final GuardianAccessGuard guard;

  public GuardianTriageService(
      AppointmentTriageRepository triages,
      AppointmentRepository appointments,
      GuardianRepository guardians,
      GuardianAccessGuard guard) {
    this.triages = triages;
    this.appointments = appointments;
    this.guardians = guardians;
    this.guard = guard;
  }

  @Transactional
  public TriageResponse save(
      UUID accountId, UUID patientId, UUID appointmentId, SaveTriageRequest req) {
    UUID guardianId = guard.requireLinkedGuardian(accountId, patientId);
    Appointment appointment =
        appointments
            .findScoped(patientId, appointmentId)
            .orElseThrow(GuardianTriageService::notFound);
    if (appointment.getStatus() != AppointmentStatus.SCHEDULED
        && appointment.getStatus() != AppointmentStatus.CONFIRMED) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Esta consulta não recebe mais o preparo.");
    }
    Guardian author = guardians.findById(guardianId).orElseThrow(GuardianTriageService::notFound);
    AppointmentTriage triage =
        triages
            .findScoped(patientId, appointmentId)
            .map(
                existing -> {
                  existing.update(
                      author,
                      req.mainComplaint(),
                      req.symptoms(),
                      req.startedDaysAgo(),
                      req.medications(),
                      req.questions());
                  return existing;
                })
            .orElseGet(
                () ->
                    triages.save(
                        new AppointmentTriage(
                            appointment,
                            author,
                            req.mainComplaint(),
                            req.symptoms(),
                            req.startedDaysAgo(),
                            req.medications(),
                            req.questions())));
    return TriageMapper.toResponse(triage);
  }

  @Transactional(readOnly = true)
  public Optional<TriageResponse> find(UUID accountId, UUID patientId, UUID appointmentId) {
    guard.requireLinkedPatient(accountId, patientId);
    return triages.findScoped(patientId, appointmentId).map(TriageMapper::toResponse);
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Agendamento não encontrado.");
  }
}
