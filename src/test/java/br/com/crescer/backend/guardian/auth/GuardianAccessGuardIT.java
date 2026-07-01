package br.com.crescer.backend.guardian.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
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
 * IDOR é a falha mais grave possível aqui (P-06/RN-16): um responsável jamais pode ver o filho de
 * outro. Este teste prova que o {@link GuardianAccessGuard} nega o acesso cruzado — inclusive entre
 * clínicas, já que no fluxo do responsável o filtro de tenant não está ativo e o escopo é o
 * vínculo. Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianAccessGuardIT {

  @Autowired private TestEntityManager em;
  @Autowired private GuardianAccountRepository accounts;
  @Autowired private GuardianPatientLinkRepository links;

  private GuardianAccessGuard guard;

  private UUID accountA;
  private UUID guardianAId;
  private UUID childA;
  private UUID childB;

  @BeforeEach
  void seed() {
    guard = new GuardianAccessGuard(accounts, links);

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
    em.flush();
    em.clear();

    accountA = accA.getId();
    guardianAId = guardianA.getId();
    childA = patientA.getId();
    childB = patientB.getId();
  }

  @Test
  void resolvesGuardianOfEnabledAccount() {
    assertThat(guard.guardianIdFor(accountA)).isEqualTo(guardianAId);
  }

  @Test
  void allowsAccessToOwnChild() {
    guard.requireLinkedPatient(accountA, childA);
  }

  @Test
  void deniesAccessToAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> guard.requireLinkedPatient(accountA, childB))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void deniesAccessForUnknownAccountWith403() {
    assertThatThrownBy(() -> guard.requireLinkedPatient(UUID.randomUUID(), childA))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void listsOnlyLinkedChildren() {
    assertThat(guard.linkedChildren(accountA))
        .extracting(GuardianPatientLink::getPatient)
        .extracting(Patient::getId)
        .containsExactly(childA);
  }
}
