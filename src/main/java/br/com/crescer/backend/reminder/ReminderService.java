package br.com.crescer.backend.reminder;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.vaccine.AppliedDoseRef;
import br.com.crescer.backend.vaccine.AppliedVaccineRepository;
import br.com.crescer.backend.vaccine.DoseStatus;
import br.com.crescer.backend.vaccine.DoseStatusLine;
import br.com.crescer.backend.vaccine.ScheduledDose;
import br.com.crescer.backend.vaccine.VaccinationStatusCalculator;
import br.com.crescer.backend.vaccine.VaccineSchedule;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Motor dos lembretes proativos (RN-09): decide o que avisar e para quem. Duas varreduras —
 * consulta de amanhã e vacina atrasada — que, para cada criança, chegam aos responsáveis com
 * e-mail. A deduplicação garante um aviso por janela. Roda em job de sistema, sem tenant: as
 * varreduras são globais de propósito. O canal (hoje e-mail) fica no {@link ReminderMailer}.
 */
@Service
public class ReminderService {

  private final AppointmentRepository appointments;
  private final PatientRepository patients;
  private final GuardianPatientLinkRepository guardianLinks;
  private final AppliedVaccineRepository appliedVaccines;
  private final VaccineSchedule schedule;
  private final VaccinationStatusCalculator calculator;
  private final ReminderDedupStore dedup;
  private final ReminderMailer mailer;
  private final ReminderProperties props;
  private final Clock clock;

  public ReminderService(
      AppointmentRepository appointments,
      PatientRepository patients,
      GuardianPatientLinkRepository guardianLinks,
      AppliedVaccineRepository appliedVaccines,
      VaccineSchedule schedule,
      VaccinationStatusCalculator calculator,
      ReminderDedupStore dedup,
      ReminderMailer mailer,
      ReminderProperties props,
      Clock clock) {
    this.appointments = appointments;
    this.patients = patients;
    this.guardianLinks = guardianLinks;
    this.appliedVaccines = appliedVaccines;
    this.schedule = schedule;
    this.calculator = calculator;
    this.dedup = dedup;
    this.mailer = mailer;
    this.props = props;
    this.clock = clock;
  }

  /** Lembra os responsáveis das consultas marcadas para amanhã. Devolve quantos avisos saíram. */
  @Transactional(readOnly = true)
  public int remindUpcomingAppointments() {
    ZoneId zone = ZoneId.of(props.getZone());
    LocalDate tomorrow = LocalDate.now(clock.withZone(zone)).plusDays(1);
    Instant from = tomorrow.atStartOfDay(zone).toInstant();
    Instant to = tomorrow.atTime(LocalTime.MAX).atZone(zone).toInstant();

    int sent = 0;
    for (Appointment appointment : appointments.findAgenda(from, to)) {
      if (!isActive(appointment)) {
        continue;
      }
      Patient patient = appointment.getPatient();
      for (Guardian guardian : guardiansWithEmail(patient.getId())) {
        String key = "appt:" + appointment.getId() + ":" + guardian.getId();
        if (dedup.markIfFirst(key, props.getAppointmentDedupTtl())) {
          mailer.sendAppointmentReminder(
              guardian.getEmail(),
              guardian.getFullName(),
              patient.getFullName(),
              appointment.getScheduledAt());
          sent++;
        }
      }
    }
    return sent;
  }

  /**
   * Lembra os responsáveis das vacinas em atraso de cada criança. Devolve quantos avisos saíram.
   */
  @Transactional(readOnly = true)
  public int remindOverdueVaccines() {
    LocalDate today = LocalDate.now(clock.withZone(ZoneId.of(props.getZone())));
    List<ScheduledDose> doses = schedule.doses();

    int sent = 0;
    for (Patient patient : patients.findAllActive()) {
      List<String> overdue = overdueVaccineNames(patient, today, doses);
      if (overdue.isEmpty()) {
        continue;
      }
      for (Guardian guardian : guardiansWithEmail(patient.getId())) {
        String key = "vaccine:" + patient.getId() + ":" + guardian.getId();
        if (dedup.markIfFirst(key, props.getVaccineDedupTtl())) {
          mailer.sendOverdueVaccineReminder(
              guardian.getEmail(), guardian.getFullName(), patient.getFullName(), overdue);
          sent++;
        }
      }
    }
    return sent;
  }

  private List<String> overdueVaccineNames(
      Patient patient, LocalDate today, List<ScheduledDose> doses) {
    List<AppliedDoseRef> applied =
        appliedVaccines.findByPatient(patient.getId()).stream()
            .map(v -> new AppliedDoseRef(v.getVaccineCode(), v.getDoseNumber(), v.getAppliedOn()))
            .toList();
    return calculator.compute(patient.getBirthDate(), today, doses, applied).stream()
        .filter(line -> line.status() == DoseStatus.OVERDUE)
        .map(DoseStatusLine::vaccineName)
        .toList();
  }

  private List<Guardian> guardiansWithEmail(UUID patientId) {
    return guardianLinks.findByPatient(patientId).stream()
        .map(GuardianPatientLink::getGuardian)
        .filter(guardian -> guardian.getEmail() != null && !guardian.getEmail().isBlank())
        .toList();
  }

  private static boolean isActive(Appointment appointment) {
    return appointment.getStatus() == AppointmentStatus.SCHEDULED
        || appointment.getStatus() == AppointmentStatus.CONFIRMED;
  }
}
