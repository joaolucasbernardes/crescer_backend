package br.com.crescer.backend.notification;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.message.Message;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.notification.dto.UnreadMessageNotification;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;

/**
 * O dock de notificações do médico não pode vazar mensagens entre clínicas (IDOR, P-06) e só mostra
 * o que ainda está por ler. Prova que a consulta escopada respeita o tenant e ignora as já lidas.
 * Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class NotificationIsolationIT {

  @Autowired private TestEntityManager em;
  @Autowired private MessageRepository messages;

  private UUID clinicAId;
  private UUID clinicBId;
  private UUID unreadFromA;
  private UUID unreadFromB;

  @BeforeEach
  void seed() {
    Clinic clinicA = em.persist(new Clinic("Clínica A"));
    Clinic clinicB = em.persist(new Clinic("Clínica B"));

    Patient childA =
        em.persist(new Patient(clinicA, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));
    Patient childReadA =
        em.persist(new Patient(clinicA, "Alice", LocalDate.of(2024, 4, 1), BiologicalSex.FEMALE));
    Patient childB =
        em.persist(new Patient(clinicB, "Beto", LocalDate.of(2024, 5, 1), BiologicalSex.MALE));

    Guardian momA = em.persist(new Guardian(clinicA, "Mãe da Ana", null, "ana@lar.com", null));
    Guardian momReadA =
        em.persist(new Guardian(clinicA, "Mãe da Alice", null, "alice@lar.com", null));
    Guardian dadB = em.persist(new Guardian(clinicB, "Pai do Beto", null, "beto@lar.com", null));

    Message fromA = em.persist(new Message(childA, momA, "Ana está com febre desde ontem."));
    em.persist(new Message(childReadA, momReadA, "Já melhorou, obrigada."));
    Message fromB = em.persist(new Message(childB, dadB, "Beto tossindo à noite."));
    em.flush();

    // A mensagem da Alice já foi lida pela equipe: não deve aparecer no dock.
    messages.markGuardianMessagesReadByClinic(childReadA.getId(), Instant.now());
    em.flush();
    em.clear();

    clinicAId = clinicA.getId();
    clinicBId = clinicB.getId();
    unreadFromA = fromA.getId();
    unreadFromB = fromB.getId();
  }

  @Test
  void showsOnlyUnreadGuardianMessagesOfCurrentClinic() {
    useClinic(clinicAId);
    assertThat(messages.findUnreadForClinic(Pageable.unpaged()))
        .extracting(UnreadMessageNotification::messageId)
        .containsExactly(unreadFromA);
  }

  @Test
  void neverLeaksMessagesFromAnotherClinic() {
    useClinic(clinicBId);
    assertThat(messages.findUnreadForClinic(Pageable.unpaged()))
        .extracting(UnreadMessageNotification::messageId)
        .containsExactly(unreadFromB);
  }

  private void useClinic(UUID clinicId) {
    em.getEntityManager()
        .unwrap(Session.class)
        .enableFilter(TenantContext.FILTER_NAME)
        .setParameter(TenantContext.PARAM_CLINIC_ID, clinicId);
  }
}
