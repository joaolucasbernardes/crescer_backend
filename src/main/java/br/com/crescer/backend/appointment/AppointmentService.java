package br.com.crescer.backend.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.billing.ServiceType;
import br.com.crescer.backend.billing.ServiceTypeRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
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
  private final UserRepository users;
  private final TelemedicineSessionRepository sessions;
  private final ServiceTypeRepository serviceTypes;
  private final ApplicationEventPublisher events;

  public AppointmentService(
      AppointmentRepository appointments,
      PatientRepository patients,
      ClinicRepository clinics,
      UserRepository users,
      TelemedicineSessionRepository sessions,
      ServiceTypeRepository serviceTypes,
      ApplicationEventPublisher events) {
    this.appointments = appointments;
    this.patients = patients;
    this.clinics = clinics;
    this.users = users;
    this.sessions = sessions;
    this.serviceTypes = serviceTypes;
    this.events = events;
  }

  @Transactional
  public AppointmentResponse schedule(
      UUID patientId,
      Instant scheduledAt,
      String reason,
      AppointmentModality modality,
      UUID professionalId,
      UUID serviceTypeId) {
    Patient patient = scopedPatient(patientId);
    UUID clinicId = currentClinicId();
    Clinic clinic = clinics.getReferenceById(clinicId);
    User professional = resolveProfessional(modality, professionalId, clinicId);

    Appointment appointment =
        new Appointment(clinic, patient, scheduledAt, reason, modality, professional);
    if (serviceTypeId != null) {
      appointment.setServiceType(resolveServiceType(serviceTypeId));
    }
    appointment = appointments.save(appointment);

    TelemedicineStatus telemedicineStatus = null;
    if (modality == AppointmentModality.TELEMEDICINE) {
      TelemedicineSession session =
          sessions.save(new TelemedicineSession(clinic, appointment, newRoomName()));
      telemedicineStatus = session.getStatus();
    }
    return AppointmentMapper.toResponse(appointment, telemedicineStatus);
  }

  @Transactional(readOnly = true)
  public List<AppointmentResponse> listByPatient(UUID patientId) {
    scopedPatient(patientId);
    return withTelemedicineStatus(appointments.findByPatient(patientId));
  }

  @Transactional(readOnly = true)
  public List<AppointmentResponse> agenda(Instant from, Instant to) {
    return withTelemedicineStatus(appointments.findAgenda(from, to));
  }

  @Transactional
  public AppointmentResponse confirm(UUID patientId, UUID appointmentId) {
    return transition(patientId, appointmentId, Appointment::confirm);
  }

  @Transactional
  public AppointmentResponse cancel(UUID patientId, UUID appointmentId) {
    return transition(
        patientId,
        appointmentId,
        appointment -> {
          appointment.cancel();
          // Cancelar a consulta fecha a sala de teleconsulta, se houver.
          sessions.findByAppointmentId(appointment.getId()).ifPresent(TelemedicineSession::cancel);
        });
  }

  @Transactional
  public AppointmentResponse complete(UUID patientId, UUID appointmentId) {
    return transition(
        patientId,
        appointmentId,
        appointment -> {
          appointment.complete();
          // O Financeiro escuta e gera a cobrança pendente na mesma transação (RN — cobrança nasce
          // da consulta concluída). Sem tipo de atendimento, nada é gerado.
          events.publishEvent(new AppointmentCompletedEvent(appointment));
        });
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
    return AppointmentMapper.toResponse(appointment, statusOf(appointmentId));
  }

  /** Anexa a situação da sala a cada agendamento numa só consulta (evita N+1). */
  private List<AppointmentResponse> withTelemedicineStatus(List<Appointment> list) {
    List<UUID> ids = list.stream().map(Appointment::getId).toList();
    Map<UUID, TelemedicineStatus> statusByAppointment =
        sessions.findByAppointmentIds(ids).stream()
            .collect(
                Collectors.toMap(s -> s.getAppointment().getId(), TelemedicineSession::getStatus));
    return list.stream()
        .map(a -> AppointmentMapper.toResponse(a, statusByAppointment.get(a.getId())))
        .toList();
  }

  private TelemedicineStatus statusOf(UUID appointmentId) {
    return sessions
        .findByAppointmentId(appointmentId)
        .map(TelemedicineSession::getStatus)
        .orElse(null);
  }

  /** Telemedicina exige um médico responsável (anfitrião da sala); presencial pode não ter. */
  private User resolveProfessional(
      AppointmentModality modality, UUID professionalId, UUID clinicId) {
    if (professionalId == null) {
      if (modality == AppointmentModality.TELEMEDICINE) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Telemedicina exige um médico responsável.");
      }
      return null;
    }
    User professional =
        users
            .findScopedById(professionalId, clinicId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Médico responsável inválido."));
    if (!professional.hasClinicalRole()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "O responsável pela consulta deve ser um médico.");
    }
    return professional;
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private ServiceType resolveServiceType(UUID serviceTypeId) {
    return serviceTypes
        .findScopedById(serviceTypeId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Tipo de atendimento inválido."));
  }

  private static String newRoomName() {
    return "tc-" + UUID.randomUUID().toString().replace("-", "");
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
