package br.com.crescer.backend.guardian;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Garante que o vínculo responsável↔criança (com consentimento) não vaza entre clínicas (P-06) e
 * que o consentimento registrado é recuperável (RN-14). Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class GuardianLinkIsolationIT {

  @Autowired private TestEntityManager em;
  @Autowired private GuardianPatientLinkRepository links;

  @Test
  void linksAreScopedToClinicAndKeepConsent() {
    Clinic clinicA = em.persist(new Clinic("Clínica A"));
    Clinic clinicB = em.persist(new Clinic("Clínica B"));
    Patient patient =
        em.persist(new Patient(clinicA, "Bia", LocalDate.of(2023, 1, 1), BiologicalSex.FEMALE));
    Guardian guardian = em.persist(new Guardian(clinicA, "Mãe da Bia", null, null, null));
    Instant consentAt = Instant.parse("2026-06-16T12:00:00Z");
    em.persist(
        new GuardianPatientLink(
            clinicA, guardian, patient, Relationship.MOTHER, "termo-v1", consentAt));
    em.flush();
    em.clear();

    // Tenant = clínica B: não enxerga o vínculo da clínica A.
    useClinic(clinicB.getId());
    assertThat(links.findByPatient(patient.getId())).isEmpty();
    assertThat(links.findScoped(patient.getId(), guardian.getId())).isEmpty();

    // Tenant = clínica A: enxerga o vínculo com o consentimento registrado intacto.
    useClinic(clinicA.getId());
    assertThat(links.findByPatient(patient.getId())).hasSize(1);
    GuardianPatientLink found = links.findScoped(patient.getId(), guardian.getId()).orElseThrow();
    assertThat(found.getConsentTermVersion()).isEqualTo("termo-v1");
    assertThat(found.getConsentGrantedAt()).isEqualTo(consentAt);
    assertThat(found.getRelationship()).isEqualTo(Relationship.MOTHER);
  }

  private void useClinic(UUID clinicId) {
    em.getEntityManager()
        .unwrap(Session.class)
        .enableFilter(TenantContext.FILTER_NAME)
        .setParameter(TenantContext.PARAM_CLINIC_ID, clinicId);
  }
}
