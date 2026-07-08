package br.com.crescer.backend.billing;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantContext;
import java.math.BigDecimal;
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
 * Isolamento por clínica no Financeiro (P-06): tabela de preços e cobranças de uma clínica não
 * aparecem para outra — dado financeiro é sensível e não pode vazar. Roda no CI (Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class BillingIsolationIT {

  @Autowired private TestEntityManager em;
  @Autowired private ServiceTypeRepository serviceTypes;
  @Autowired private ChargeRepository charges;

  @Test
  void scopedQueriesNeverLeakAcrossClinics() {
    Clinic clinicA = em.persist(new Clinic("Clínica A"));
    Clinic clinicB = em.persist(new Clinic("Clínica B"));
    Patient patientOfA =
        em.persist(
            new Patient(clinicA, "Ana Lima", LocalDate.of(2021, 3, 10), BiologicalSex.FEMALE));
    ServiceType serviceOfA =
        em.persist(
            new ServiceType(
                clinicA, "Consulta", null, new BigDecimal("200.00"), ServiceTypeKind.CONSULTATION));
    Charge chargeOfA =
        em.persist(
            new Charge(
                clinicA,
                patientOfA,
                null,
                serviceOfA,
                "Consulta",
                new BigDecimal("200.00"),
                null,
                null));
    em.flush();
    em.clear();

    // Tenant = clínica B: nada da clínica A aparece.
    useClinic(clinicB.getId());
    assertThat(serviceTypes.findScopedById(serviceOfA.getId())).isEmpty();
    assertThat(charges.findScopedById(chargeOfA.getId())).isEmpty();

    // Tenant = clínica A: enxerga o que é seu.
    useClinic(clinicA.getId());
    assertThat(serviceTypes.findScopedById(serviceOfA.getId())).isPresent();
    assertThat(charges.findScopedById(chargeOfA.getId())).isPresent();
  }

  private void useClinic(UUID clinicId) {
    em.getEntityManager()
        .unwrap(Session.class)
        .enableFilter(TenantContext.FILTER_NAME)
        .setParameter(TenantContext.PARAM_CLINIC_ID, clinicId);
  }
}
