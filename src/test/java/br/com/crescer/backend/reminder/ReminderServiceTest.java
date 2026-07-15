package br.com.crescer.backend.reminder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.vaccine.AppliedVaccineRepository;
import br.com.crescer.backend.vaccine.DoseStatus;
import br.com.crescer.backend.vaccine.DoseStatusLine;
import br.com.crescer.backend.vaccine.VaccinationStatusCalculator;
import br.com.crescer.backend.vaccine.VaccineSchedule;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Motor de lembretes: confere o roteamento (criança → responsáveis com e-mail), a deduplicação (não
 * repete dentro da janela) e o gatilho por atraso vacinal. Camada de serviço (Mockito).
 */
@ExtendWith(MockitoExtension.class)
class ReminderServiceTest {

  @Mock private AppointmentRepository appointments;
  @Mock private PatientRepository patients;
  @Mock private GuardianPatientLinkRepository guardianLinks;
  @Mock private AppliedVaccineRepository appliedVaccines;
  @Mock private VaccineSchedule schedule;
  @Mock private VaccinationStatusCalculator calculator;
  @Mock private ReminderDedupStore dedup;
  @Mock private ReminderMailer mailer;
  @Mock private ReminderPushNotifier push;

  private final ReminderProperties props = new ReminderProperties();
  private final Clock clock = Clock.fixed(Instant.parse("2026-07-10T12:00:00Z"), ZoneId.of("UTC"));

  private ReminderService service() {
    return new ReminderService(
        appointments,
        patients,
        guardianLinks,
        appliedVaccines,
        schedule,
        calculator,
        dedup,
        mailer,
        push,
        props,
        clock);
  }

  private Guardian guardian(String email) {
    return new Guardian(new Clinic("Clínica"), "Maria", "12345678901", email, "119");
  }

  private GuardianPatientLink linkTo(Guardian guardian) {
    GuardianPatientLink link = mock(GuardianPatientLink.class);
    when(link.getGuardian()).thenReturn(guardian);
    return link;
  }

  @Test
  void sendsAppointmentReminderToGuardianWithEmail() {
    UUID patientId = UUID.randomUUID();
    Instant when = Instant.parse("2026-07-11T13:00:00Z");
    Patient patient = mock(Patient.class);
    when(patient.getId()).thenReturn(patientId);
    when(patient.getFullName()).thenReturn("Sofia");
    Appointment appointment = mock(Appointment.class);
    when(appointment.getStatus()).thenReturn(AppointmentStatus.SCHEDULED);
    when(appointment.getPatient()).thenReturn(patient);
    when(appointment.getId()).thenReturn(UUID.randomUUID());
    when(appointment.getScheduledAt()).thenReturn(when);

    GuardianPatientLink link = linkTo(guardian("maria@lar.com"));
    when(appointments.findAgenda(any(), any())).thenReturn(List.of(appointment));
    when(guardianLinks.findByPatient(patientId)).thenReturn(List.of(link));
    when(dedup.markIfFirst(anyString(), eq(props.getAppointmentDedupTtl()))).thenReturn(true);

    int sent = service().remindUpcomingAppointments();

    assertThat(sent).isEqualTo(1);
    verify(mailer).sendAppointmentReminder("maria@lar.com", "Maria", "Sofia", when);
  }

  @Test
  void skipsAppointmentReminderWhenAlreadySentInWindow() {
    UUID patientId = UUID.randomUUID();
    Patient patient = mock(Patient.class);
    when(patient.getId()).thenReturn(patientId);
    Appointment appointment = mock(Appointment.class);
    when(appointment.getStatus()).thenReturn(AppointmentStatus.CONFIRMED);
    when(appointment.getPatient()).thenReturn(patient);
    when(appointment.getId()).thenReturn(UUID.randomUUID());

    GuardianPatientLink link = linkTo(guardian("maria@lar.com"));
    when(appointments.findAgenda(any(), any())).thenReturn(List.of(appointment));
    when(guardianLinks.findByPatient(patientId)).thenReturn(List.of(link));
    when(dedup.markIfFirst(anyString(), any())).thenReturn(false);

    int sent = service().remindUpcomingAppointments();

    assertThat(sent).isZero();
    verifyNoInteractions(mailer);
  }

  @Test
  void ignoresGuardianWithoutAnyChannel() {
    UUID patientId = UUID.randomUUID();
    Patient patient = mock(Patient.class);
    when(patient.getId()).thenReturn(patientId);
    Appointment appointment = mock(Appointment.class);
    when(appointment.getStatus()).thenReturn(AppointmentStatus.SCHEDULED);
    when(appointment.getPatient()).thenReturn(patient);

    GuardianPatientLink link = linkTo(guardian("  "));
    when(appointments.findAgenda(any(), any())).thenReturn(List.of(appointment));
    when(guardianLinks.findByPatient(patientId)).thenReturn(List.of(link));
    when(push.canNotify(any())).thenReturn(false);

    int sent = service().remindUpcomingAppointments();

    assertThat(sent).isZero();
    verifyNoInteractions(dedup, mailer);
  }

  @Test
  void sendsPushWhenGuardianHasDeviceButNoEmail() {
    UUID patientId = UUID.randomUUID();
    Instant when = Instant.parse("2026-07-11T13:00:00Z");
    Patient patient = mock(Patient.class);
    when(patient.getId()).thenReturn(patientId);
    when(patient.getFullName()).thenReturn("Sofia");
    Appointment appointment = mock(Appointment.class);
    when(appointment.getStatus()).thenReturn(AppointmentStatus.SCHEDULED);
    when(appointment.getPatient()).thenReturn(patient);
    when(appointment.getId()).thenReturn(UUID.randomUUID());
    when(appointment.getScheduledAt()).thenReturn(when);

    Guardian guardian = guardian("  ");
    GuardianPatientLink link = linkTo(guardian);
    when(appointments.findAgenda(any(), any())).thenReturn(List.of(appointment));
    when(guardianLinks.findByPatient(patientId)).thenReturn(List.of(link));
    when(push.canNotify(any())).thenReturn(true);
    when(dedup.markIfFirst(anyString(), eq(props.getAppointmentDedupTtl()))).thenReturn(true);

    int sent = service().remindUpcomingAppointments();

    assertThat(sent).isEqualTo(1);
    verifyNoInteractions(mailer);
    verify(push).sendAppointmentReminder(guardian.getId(), "Sofia", when);
  }

  @Test
  void sendsOverdueVaccineReminderWhenACalendarDoseIsOverdue() {
    UUID patientId = UUID.randomUUID();
    Patient patient = mock(Patient.class);
    when(patient.getId()).thenReturn(patientId);
    when(patient.getFullName()).thenReturn("Sofia");
    when(patient.getBirthDate()).thenReturn(LocalDate.of(2025, 1, 1));

    GuardianPatientLink link = linkTo(guardian("maria@lar.com"));
    when(patients.findAllActive()).thenReturn(List.of(patient));
    when(schedule.doses()).thenReturn(List.of());
    when(appliedVaccines.findByPatient(patientId)).thenReturn(List.of());
    when(calculator.compute(any(), any(), any(), any()))
        .thenReturn(
            List.of(
                new DoseStatusLine(
                    "BCG", "BCG", 1, LocalDate.of(2025, 1, 2), DoseStatus.OVERDUE, null)));
    when(guardianLinks.findByPatient(patientId)).thenReturn(List.of(link));
    when(dedup.markIfFirst(anyString(), eq(props.getVaccineDedupTtl()))).thenReturn(true);

    int sent = service().remindOverdueVaccines();

    assertThat(sent).isEqualTo(1);
    verify(mailer).sendOverdueVaccineReminder("maria@lar.com", "Maria", "Sofia", List.of("BCG"));
  }

  @Test
  void doesNotRemindWhenNoVaccineIsOverdue() {
    UUID patientId = UUID.randomUUID();
    Patient patient = mock(Patient.class);
    when(patient.getId()).thenReturn(patientId);
    when(patient.getBirthDate()).thenReturn(LocalDate.of(2025, 1, 1));

    when(patients.findAllActive()).thenReturn(List.of(patient));
    when(schedule.doses()).thenReturn(List.of());
    when(appliedVaccines.findByPatient(patientId)).thenReturn(List.of());
    when(calculator.compute(any(), any(), any(), any()))
        .thenReturn(
            List.of(
                new DoseStatusLine(
                    "BCG", "BCG", 1, LocalDate.of(2026, 1, 1), DoseStatus.DUE, null)));

    int sent = service().remindOverdueVaccines();

    assertThat(sent).isZero();
    verifyNoInteractions(mailer);
  }
}
