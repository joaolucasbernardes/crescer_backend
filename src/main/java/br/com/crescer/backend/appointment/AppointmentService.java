package br.com.crescer.backend.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.billing.ServiceType;
import br.com.crescer.backend.billing.ServiceTypeRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.doctor.PatientDoctorLinkRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.security.CurrentActor;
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
  private final PatientAccessService patientAccess;
  private final PatientDoctorLinkRepository patientDoctorLinks;
  private final ClinicRepository clinics;
  private final UserRepository users;
  private final TelemedicineSessionRepository sessions;
  private final ServiceTypeRepository serviceTypes;
  private final ApplicationEventPublisher events;

  public AppointmentService(
      AppointmentRepository appointments,
      PatientAccessService patientAccess,
      PatientDoctorLinkRepository patientDoctorLinks,
      ClinicRepository clinics,
      UserRepository users,
      TelemedicineSessionRepository sessions,
      ServiceTypeRepository serviceTypes,
      ApplicationEventPublisher events) {
    this.appointments = appointments;
    this.patientAccess = patientAccess;
    this.patientDoctorLinks = patientDoctorLinks;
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
    Patient patient = patientAccess.requireAccessible(patientId);
    UUID clinicId = currentClinicId();
    Clinic clinic = clinics.getReferenceById(clinicId);
    User professional = resolveLinkedDoctor(patientId, professionalId, clinicId);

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
    patientAccess.requireAccessible(patientId);
    return withTelemedicineStatus(appointments.findByPatient(patientId));
  }

  /**
   * Agenda da janela escopada por papel (P-06): ADMIN/SECRETARIA veem a clínica inteira; um MEDICO
   * vê apenas os agendamentos dos pacientes vinculados a ele.
   */
  @Transactional(readOnly = true)
  public List<AppointmentResponse> agenda(Instant from, Instant to) {
    if (CurrentActor.managesWholeClinic()) {
      return withTelemedicineStatus(appointments.findAgenda(from, to));
    }
    UUID doctorId =
        CurrentActor.id()
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não identificado."));
    return withTelemedicineStatus(appointments.findAgendaForDoctor(from, to, doctorId));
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
    patientAccess.requireAccessible(patientId);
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

  /**
   * Médico responsável da consulta: precisa ser um médico da clínica e estar vinculado ao paciente.
   * A checagem do vínculo fecha o furo mesmo que o cliente envie um id qualquer (P-06). Na
   * telemedicina, este médico é também o anfitrião da sala.
   */
  private User resolveLinkedDoctor(UUID patientId, UUID professionalId, UUID clinicId) {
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
    if (!patientDoctorLinks.existsByPatientIdAndDoctorId(patientId, professionalId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Médico não vinculado a este paciente.");
    }
    return professional;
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
