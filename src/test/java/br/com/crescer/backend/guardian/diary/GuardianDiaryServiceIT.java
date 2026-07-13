package br.com.crescer.backend.guardian.diary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.diary.DailyRecordRepository;
import br.com.crescer.backend.diary.DailyRecordType;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.guardian.diary.dto.CreateDailyRecordRequest;
import br.com.crescer.backend.guardian.triage.GuardianTriageService;
import br.com.crescer.backend.guardian.triage.dto.SaveTriageRequest;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.triage.AppointmentTriageRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Fase E (RN-15): o diário e a triagem são a primeira superfície de ESCRITA do responsável no
 * prontuário — prova o caminho feliz (autoria e faixas de valor) e a negação cruzada (IDOR, P-06).
 * Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianDiaryServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private DailyRecordRepository records;
  @Autowired private AppointmentTriageRepository triages;
  @Autowired private AppointmentRepository appointments;
  @Autowired private PatientRepository patients;
  @Autowired private GuardianRepository guardians;
  @Autowired private GuardianAccountRepository accounts;
  @Autowired private GuardianPatientLinkRepository links;

  private GuardianDiaryService diaryService;
  private GuardianTriageService triageService;

  private UUID accountA;
  private UUID childA;
  private UUID childB;
  private UUID appointmentA;

  @BeforeEach
  void seed() {
    GuardianAccessGuard guard = new GuardianAccessGuard(accounts, links);
    diaryService = new GuardianDiaryService(records, patients, guardians, guard);
    triageService = new GuardianTriageService(triages, appointments, guardians, guard);

    Clinic clinicA = em.persist(new Clinic("Clínica A"));
    Clinic clinicB = em.persist(new Clinic("Clínica B"));

    Patient patientA =
        em.persist(new Patient(clinicA, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));
    Patient patientB =
        em.persist(new Patient(clinicB, "Beto", LocalDate.of(2024, 5, 1), BiologicalSex.MALE));

    Guardian guardianA = em.persist(new Guardian(clinicA, "Mãe da Ana", null, "ana@lar.com", null));
    Guardian guardianB =
        em.persist(new Guardian(clinicB, "Pai do Beto", null, "beto@lar.com", null));

    Instant consentAt = Instant.parse("2026-06-16T12:00:00Z");
    em.persist(
        new GuardianPatientLink(
            clinicA, guardianA, patientA, Relationship.MOTHER, "termo-v1", consentAt));
    em.persist(
        new GuardianPatientLink(
            clinicB, guardianB, patientB, Relationship.FATHER, "termo-v1", consentAt));

    GuardianAccount accA = em.persist(new GuardianAccount(guardianA, "ana@lar.com", "hash-a"));
    em.persist(new GuardianAccount(guardianB, "beto@lar.com", "hash-b"));

    Appointment appointment =
        em.persist(
            new Appointment(
                clinicA, patientA, Instant.parse("2026-07-20T13:00:00Z"), "Retorno de rotina"));

    em.flush();
    em.clear();

    accountA = accA.getId();
    childA = patientA.getId();
    childB = patientB.getId();
    appointmentA = appointment.getId();
  }

  @Test
  void createsAndListsDiaryEntryAttributedToTheGuardian() {
    var created =
        diaryService.create(
            accountA,
            childA,
            new CreateDailyRecordRequest(
                DailyRecordType.FEVER,
                new BigDecimal("38.20"),
                "Febre à noite",
                Instant.parse("2026-07-13T02:00:00Z")));

    assertThat(created.guardianName()).isEqualTo("Mãe da Ana");
    assertThat(created.reviewedAt()).isNull();

    var list = diaryService.list(accountA, childA);
    assertThat(list).singleElement().satisfies(r -> assertThat(r.id()).isEqualTo(created.id()));
  }

  @Test
  void rejectsValueOutsideSanityRange() {
    var request =
        new CreateDailyRecordRequest(
            DailyRecordType.FEVER,
            new BigDecimal("52"),
            null,
            Instant.parse("2026-07-13T02:00:00Z"));

    assertThatThrownBy(() -> diaryService.create(accountA, childA, request))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void deniesWritingDiaryOfAnotherGuardianChildWith404() {
    var request =
        new CreateDailyRecordRequest(
            DailyRecordType.NOTE, null, "tentativa", Instant.parse("2026-07-13T02:00:00Z"));

    assertThatThrownBy(() -> diaryService.create(accountA, childB, request))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void savesAndRevisesTriageForOwnChildAppointment() {
    var saved =
        triageService.save(
            accountA,
            childA,
            appointmentA,
            new SaveTriageRequest("Tosse há 3 dias", "tosse seca à noite", 3, null, null));
    assertThat(saved.mainComplaint()).isEqualTo("Tosse há 3 dias");

    var revised =
        triageService.save(
            accountA,
            childA,
            appointmentA,
            new SaveTriageRequest("Tosse com febre", "piorou hoje", 4, "dipirona ontem", null));

    // Revisar não duplica: continua um preparo só por agendamento, com a última versão.
    assertThat(revised.id()).isEqualTo(saved.id());
    assertThat(triageService.find(accountA, childA, appointmentA))
        .hasValueSatisfying(t -> assertThat(t.mainComplaint()).isEqualTo("Tosse com febre"));
  }

  @Test
  void deniesTriageThroughAnotherChildWith404() {
    var request = new SaveTriageRequest("Tentativa cruzada", null, null, null, null);

    assertThatThrownBy(() -> triageService.save(accountA, childB, appointmentA, request))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
