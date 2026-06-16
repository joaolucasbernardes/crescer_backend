package br.com.crescer.backend.patient;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;

/**
 * Isolamento por clínica (P-06): garante que as consultas escopadas não vazam pacientes entre
 * clínicas — a falha de IDOR mais grave possível aqui. Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class PatientIsolationIT {

  @Autowired private TestEntityManager em;
  @Autowired private PatientRepository patients;

  @Test
  void scopedQueriesNeverLeakAcrossClinics() {
    Clinic clinicA = em.persist(new Clinic("Clínica A"));
    Clinic clinicB = em.persist(new Clinic("Clínica B"));
    Patient patientOfA =
        em.persist(
            new Patient(clinicA, "Ana Lima", LocalDate.of(2021, 3, 10), BiologicalSex.FEMALE));
    em.flush();
    em.clear();

    // Tenant = clínica B: o paciente da clínica A não deve aparecer (nem por id, nem na listagem).
    useClinic(clinicB.getId());
    assertThat(patients.findScopedById(patientOfA.getId())).isEmpty();
    assertThat(patients.findAllScoped(Pageable.unpaged())).isEmpty();

    // Tenant = clínica A: enxerga o próprio paciente.
    useClinic(clinicA.getId());
    assertThat(patients.findScopedById(patientOfA.getId())).isPresent();
    assertThat(patients.findAllScoped(Pageable.unpaged())).hasSize(1);
  }

  private void useClinic(UUID clinicId) {
    em.getEntityManager()
        .unwrap(Session.class)
        .enableFilter(TenantContext.FILTER_NAME)
        .setParameter(TenantContext.PARAM_CLINIC_ID, clinicId);
  }
}
