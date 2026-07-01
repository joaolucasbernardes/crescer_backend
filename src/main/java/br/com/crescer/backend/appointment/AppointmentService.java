package br.com.crescer.backend.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Agenda da clínica: agendar, confirmar, remarcar, cancelar. Escopado por clínica (P-06). */
@Service
public class AppointmentService {

  private final AppointmentRepository appointments;
  private final PatientRepository patients;
  private final ClinicRepository clinics;

  public AppointmentService(
      AppointmentRepository appointments, PatientRepository patients, ClinicRepository clinics) {
    this.appointments = appointments;
    this.patients = patients;
    this.clinics = clinics;
  }

  @Transactional
  public AppointmentResponse schedule(UUID patientId, Instant scheduledAt, String reason) {
    Patient patient = scopedPatient(patientId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Appointment appointment =
        appointments.save(new Appointment(clinic, patient, scheduledAt, reason));
    return toResponse(appointment);
  }

  @Transactional(readOnly = true)
  public List<AppointmentResponse> listByPatient(UUID patientId) {
    scopedPatient(patientId);
    return appointments.findByPatient(patientId).stream()
        .map(AppointmentService::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<AppointmentResponse> agenda(Instant from, Instant to) {
    return appointments.findAgenda(from, to).stream().map(AppointmentService::toResponse).toList();
  }

  @Transactional
  public AppointmentResponse confirm(UUID patientId, UUID appointmentId) {
    return transition(patientId, appointmentId, Appointment::confirm);
  }

  @Transactional
  public AppointmentResponse cancel(UUID patientId, UUID appointmentId) {
    return transition(patientId, appointmentId, Appointment::cancel);
  }

  @Transactional
  public AppointmentResponse complete(UUID patientId, UUID appointmentId) {
    return transition(patientId, appointmentId, Appointment::complete);
  }

  @Transactional
  public AppointmentResponse reschedule(
      UUID patientId, UUID appointmentId, Instant newScheduledAt) {
    return transition(patientId, appointmentId, a -> a.rescheduleTo(newScheduledAt));
  }

  private AppointmentResponse transition(
      UUID patientId, UUID appointmentId, Consumer<Appointment> change) {
    Appointment appointment =
        appointments
            .findScoped(patientId, appointmentId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Agendamento não encontrado."));
    try {
      change.accept(appointment);
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    return toResponse(appointment);
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private static AppointmentResponse toResponse(Appointment a) {
    return new AppointmentResponse(
        a.getId(),
        a.getPatient().getId(),
        a.getPatient().getFullName(),
        a.getScheduledAt(),
        a.getReason(),
        a.getStatus(),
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
