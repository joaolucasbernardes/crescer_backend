package br.com.crescer.backend.guardian.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.attachment.Attachment;
import br.com.crescer.backend.attachment.AttachmentRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.GuardianPatientLinkRepository;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.auth.GuardianAccount;
import br.com.crescer.backend.guardian.auth.GuardianAccountRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.storage.ObjectStorage;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Os anexos que o responsável lê (receitas, laudos) são dados clínicos: um pai só alcança os da
 * própria criança (P-06/IDOR). Prova o caminho feliz e a negação cruzada (404). Roda no CI
 * (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianAttachmentServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private AttachmentRepository attachments;
  @Autowired private GuardianAccountRepository accounts;
  @Autowired private GuardianPatientLinkRepository links;

  private GuardianAttachmentService service;

  private UUID accountA;
  private UUID childA;
  private UUID childB;
  private UUID attachmentA;

  @BeforeEach
  void seed() {
    GuardianAccessGuard guard = new GuardianAccessGuard(accounts, links);
    service = new GuardianAttachmentService(guard, attachments, new InMemoryStorage());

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

    Attachment receita =
        em.persist(
            new Attachment(
                clinicA,
                patientA,
                "receita.pdf",
                "application/pdf",
                1024L,
                clinicA.getId() + "/" + patientA.getId() + "/receita.pdf",
                UUID.randomUUID()));

    em.flush();
    em.clear();

    accountA = accA.getId();
    childA = patientA.getId();
    childB = patientB.getId();
    attachmentA = receita.getId();
  }

  @Test
  void listsOwnChildAttachments() {
    var result = service.list(accountA, childA);

    assertThat(result)
        .singleElement()
        .satisfies(a -> assertThat(a.fileName()).isEqualTo("receita.pdf"));
  }

  @Test
  void deniesListingAnotherGuardianChildWith404() {
    assertThatThrownBy(() -> service.list(accountA, childB))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void deniesDownloadingFromAnotherGuardianChildWith404() {
    // A criança B não tem anexo, mas mesmo o id de anexo da A não pode ser baixado no escopo de B.
    assertThatThrownBy(() -> service.download(accountA, childB, attachmentA))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  /** Storage de teste: só o suficiente para o caminho de download não tocar o storage real. */
  private static final class InMemoryStorage implements ObjectStorage {
    @Override
    public void put(String key, byte[] content, String contentType) {}

    @Override
    public StoredObject get(String key) {
      byte[] bytes = "%PDF-1.4".getBytes();
      return new StoredObject(new ByteArrayInputStream(bytes), "application/pdf", bytes.length);
    }

    @Override
    public void delete(String key) {}
  }
}
