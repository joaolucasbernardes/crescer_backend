package br.com.crescer.backend.guardian.telemedicine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.telemedicine.TelemedicineProperties;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import br.com.crescer.backend.telemedicine.TelemedicineTokenService;
import br.com.crescer.backend.telemedicine.dto.TelemedicineJoinResponse;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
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
 * O responsável só entra na teleconsulta depois que o médico abre a sala, e só na consulta do
 * próprio filho (claude.md §8, P-06/IDOR). Prova o gate "médico primeiro" (409 antes de LIVE), a
 * entrada com registro de TCLE quando LIVE, e a negação cruzada. Roda no CI (Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianTelemedicineServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private AppointmentRepository appointments;
  @Autowired private TelemedicineSessionRepository sessions;
  @Autowired private GuardianRepository guardians;
  @Autowired private GuardianAccountRepository accounts;
  @Autowired private GuardianPatientLinkRepository links;

  private GuardianTelemedicineService service;

  private UUID accountA;
  private UUID childA;
  private UUID childB;
  private UUID waitingAppointmentId;
  private UUID liveAppointmentId;

  @BeforeEach
  void seed() {
    GuardianAccessGuard guard = new GuardianAccessGuard(accounts, links);
    TelemedicineProperties props = new TelemedicineProperties();
    props.setServerUrl("wss://media.local");
    props.setApiKey("devkey");
    props.setApiSecret("0123456789abcdef0123456789abcdef");
    service =
        new GuardianTelemedicineService(
            appointments, sessions, guardians, guard, new TelemedicineTokenService(props));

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

    User medico =
        em.persist(
            new User(clinicA, "Dra. Marta", "marta@clinica.com", "hash-m", Set.of(Role.MEDICO)));

    // Sala ainda WAITING (médico não entrou).
    Appointment waiting =
        em.persist(teleAppointment(clinicA, patientA, medico, "2026-07-10T13:00:00Z"));
    em.persist(new TelemedicineSession(clinicA, waiting, "tc-waiting"));

    // Sala já LIVE (médico abriu).
    Appointment live =
        em.persist(teleAppointment(clinicA, patientA, medico, "2026-07-10T14:00:00Z"));
    TelemedicineSession liveSession = new TelemedicineSession(clinicA, live, "tc-live");
    liveSession.start(medico, Instant.parse("2026-07-10T14:00:00Z"));
    em.persist(liveSession);

    em.flush();
    em.clear();

    accountA = accA.getId();
    childA = patientA.getId();
    childB = patientB.getId();
    waitingAppointmentId = waiting.getId();
    liveAppointmentId = live.getId();
  }

  private static Appointment teleAppointment(
      Clinic clinic, Patient patient, User professional, String at) {
    return new Appointment(
        clinic,
        patient,
        Instant.parse(at),
        "Teleconsulta",
        AppointmentModality.TELEMEDICINE,
        professional);
  }

  @Test
  void deniesJoinBeforeTheDoctorOpensTheRoom() {
    assertThatThrownBy(() -> service.join(accountA, childA, waitingAppointmentId, "termo-v1"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void joinsWhenLiveAndRecordsConsent() {
    TelemedicineJoinResponse response =
        service.join(accountA, childA, liveAppointmentId, "termo-v1");

    assertThat(response.token()).isNotBlank();
    assertThat(response.serverUrl()).isEqualTo("wss://media.local");

    TelemedicineSession session = sessions.findByAppointmentId(liveAppointmentId).orElseThrow();
    assertThat(session.getGuardianJoinedAt()).isNotNull();
    assertThat(session.getGuardianConsentVersion()).isEqualTo("termo-v1");
  }

  @Test
  void reportsWaitingStatusForTheTelaPrevia() {
    assertThat(service.status(accountA, childA, waitingAppointmentId).status())
        .isEqualTo(TelemedicineStatus.WAITING);
  }

  @Test
  void deniesAccessToAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> service.join(accountA, childB, waitingAppointmentId, "termo-v1"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
