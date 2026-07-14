package br.com.crescer.backend.guardian.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.message.SenderKind;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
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
 * A agenda que o responsável lê é a superfície de leitura mais sensível a IDOR (P-06): um pai só vê
 * as consultas do próprio filho. Prova o caminho feliz (com a situação da teleconsulta anexada) e a
 * negação cruzada. Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianAppointmentServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private AppointmentRepository appointments;
  @Autowired private TelemedicineSessionRepository sessions;
  @Autowired private GuardianAccountRepository accounts;
  @Autowired private GuardianPatientLinkRepository links;
  @Autowired private GuardianRepository guardians;
  @Autowired private MessageRepository messages;

  private GuardianAppointmentService service;

  private UUID accountA;
  private UUID childA;
  private UUID childB;
  private UUID appointmentA;

  @BeforeEach
  void seed() {
    GuardianAccessGuard guard = new GuardianAccessGuard(accounts, links);
    service = new GuardianAppointmentService(appointments, sessions, guard, guardians, messages);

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

    // Uma teleconsulta agendada para a Ana, com sala já criada (WAITING).
    User medico =
        em.persist(
            new User(clinicA, "Dra. Marta", "marta@clinica.com", "hash-m", Set.of(Role.MEDICO)));
    Appointment appointment =
        em.persist(
            new Appointment(
                clinicA,
                patientA,
                Instant.parse("2026-07-10T13:00:00Z"),
                "Teleconsulta de retorno",
                AppointmentModality.TELEMEDICINE,
                medico));
    em.persist(new TelemedicineSession(clinicA, appointment, "tc-room-a"));

    em.flush();
    em.clear();

    accountA = accA.getId();
    childA = patientA.getId();
    childB = patientB.getId();
    appointmentA = appointment.getId();
  }

  @Test
  void listsOwnChildAppointmentsWithTelemedicineStatus() {
    var result = service.list(accountA, childA);

    assertThat(result).singleElement().satisfies(this::isTheTeleconsultation);
  }

  private void isTheTeleconsultation(AppointmentResponse a) {
    assertThat(a.modality()).isEqualTo(AppointmentModality.TELEMEDICINE);
    assertThat(a.telemedicineStatus()).isEqualTo(TelemedicineStatus.WAITING);
    assertThat(a.professionalName()).isEqualTo("Dra. Marta");
  }

  @Test
  void deniesListingAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> service.list(accountA, childB))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void confirmsOwnChildAppointment() {
    var result = service.confirm(accountA, childA, appointmentA);

    assertThat(result.status()).isEqualTo(AppointmentStatus.CONFIRMED);
  }

  @Test
  void deniesConfirmingThroughAnotherChildWith404() {
    // Mesmo com o id certo do agendamento, o caminho por uma criança não vinculada nega em 404.
    assertThatThrownBy(() -> service.confirm(accountA, childB, appointmentA))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void rescheduleRequestBecomesGuardianMessageInTheThread() {
    service.requestReschedule(accountA, childA, appointmentA, "viagem na semana da consulta");

    var thread = messages.findThreadByPatient(childA);
    assertThat(thread)
        .singleElement()
        .satisfies(
            m -> {
              assertThat(m.getSenderKind()).isEqualTo(SenderKind.GUARDIAN);
              assertThat(m.getContent())
                  .contains("Pedido de remarcação")
                  .contains("viagem na semana da consulta");
            });
  }
}
