package br.com.crescer.backend.guardian.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.message.Message;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.message.SenderKind;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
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
 * Mensagens do responsável são a superfície de escrita mais sensível a IDOR (P-06/RN-16): um pai
 * jamais pode ler ou escrever no prontuário do filho de outro. Este teste prova o caminho feliz
 * (própria criança) e a negação cruzada — inclusive entre clínicas, já que no fluxo do responsável
 * o filtro de tenant não está ativo e o escopo é o vínculo. Roda no CI (Postgres via
 * Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianMessageServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private MessageRepository messages;
  @Autowired private PatientRepository patients;
  @Autowired private GuardianRepository guardians;
  @Autowired private GuardianAccountRepository accounts;
  @Autowired private GuardianPatientLinkRepository links;
  @Autowired private TelemedicineSessionRepository sessions;

  private GuardianMessageService service;

  private UUID accountA;
  private UUID guardianAId;
  private UUID childA;
  private UUID childB;

  @BeforeEach
  void seed() {
    GuardianAccessGuard guard = new GuardianAccessGuard(accounts, links);
    // O storage não é exercitado aqui (o acesso é negado antes de tocar no binário).
    ObjectStorage storage =
        new ObjectStorage() {
          @Override
          public void put(String key, byte[] content, String contentType) {}

          @Override
          public ObjectStorage.StoredObject get(String key) {
            throw new UnsupportedOperationException();
          }

          @Override
          public void delete(String key) {}
        };
    service = new GuardianMessageService(messages, patients, guardians, guard, storage, sessions);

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

    // Uma mensagem da equipe para a Ana: fica não lida até o responsável abrir a conversa.
    User medico =
        em.persist(
            new User(clinicA, "Dra. Marta", "marta@clinica.com", "hash-m", Set.of(Role.MEDICO)));
    em.persist(new Message(clinicA, patientA, medico, "Retorno em 30 dias."));

    em.flush();
    em.clear();

    accountA = accA.getId();
    guardianAId = guardianA.getId();
    childA = patientA.getId();
    childB = patientB.getId();
  }

  @Test
  void postToOwnChildStoresGuardianAuthoredMessage() {
    MessageResponse created = service.post(accountA, childA, "Bom dia, ela está com febre.");

    assertThat(created.senderKind()).isEqualTo(SenderKind.GUARDIAN);
    assertThat(created.authorId()).isEqualTo(guardianAId);
    assertThat(created.authorName()).isEqualTo("Mãe da Ana");
    assertThat(created.content()).isEqualTo("Bom dia, ela está com febre.");
    assertThat(messages.findThreadByPatient(childA))
        .extracting(Message::getSenderKind)
        .containsExactly(SenderKind.CLINIC, SenderKind.GUARDIAN);
  }

  @Test
  void openingThreadMarksClinicMessagesReadByGuardian() {
    assertThat(messages.countUnreadByGuardian(childA)).isEqualTo(1);

    var thread = service.thread(accountA, childA);

    assertThat(thread).singleElement().satisfies(m -> assertThat(m.readByGuardianAt()).isNotNull());
    assertThat(messages.countUnreadByGuardian(childA)).isZero();
  }

  @Test
  void deniesReadingAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> service.thread(accountA, childB))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void deniesPostingToAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> service.post(accountA, childB, "oi"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void deniesUnknownAccountWith403() {
    assertThatThrownBy(() -> service.thread(UUID.randomUUID(), childA))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void deniesImageOfAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> service.image(accountA, childB, UUID.randomUUID()))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
