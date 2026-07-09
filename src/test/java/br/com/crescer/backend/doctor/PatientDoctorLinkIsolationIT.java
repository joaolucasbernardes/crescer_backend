package br.com.crescer.backend.doctor;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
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
 * Visão do MEDICO (P-06): um médico só enxerga os pacientes vinculados a ele, e nunca cruza
 * clínicas. Prova as consultas escopadas por médico e o vínculo. Roda no CI (Postgres via
 * Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class PatientDoctorLinkIsolationIT {

  @Autowired private TestEntityManager em;
  @Autowired private PatientRepository patients;
  @Autowired private PatientDoctorLinkRepository links;

  @Test
  void doctorOnlySeesLinkedPatientsAndNeverAcrossClinics() {
    Clinic clinicA = em.persist(new Clinic("Clínica A"));
    Clinic clinicB = em.persist(new Clinic("Clínica B"));
    User silva =
        em.persist(new User(clinicA, "Dr. Silva", "silva@a.com", "h", Set.of(Role.MEDICO)));
    User alves =
        em.persist(new User(clinicA, "Dra. Alves", "alves@a.com", "h", Set.of(Role.MEDICO)));
    Patient child =
        em.persist(new Patient(clinicA, "Ana", LocalDate.of(2022, 1, 5), BiologicalSex.FEMALE));
    // A criança é paciente da Alves, não do Silva.
    em.persist(new PatientDoctorLink(clinicA, child, alves, Instant.now(), null));
    em.flush();
    em.clear();

    useClinic(clinicA.getId());
    // Alves enxerga a criança; Silva não (não está vinculado).
    assertThat(patients.findAllScopedForDoctor(alves.getId(), Pageable.unpaged())).hasSize(1);
    assertThat(patients.findScopedByIdForDoctor(child.getId(), alves.getId())).isPresent();
    assertThat(patients.findAllScopedForDoctor(silva.getId(), Pageable.unpaged())).isEmpty();
    assertThat(patients.findScopedByIdForDoctor(child.getId(), silva.getId())).isEmpty();
    assertThat(links.existsByPatientIdAndDoctorId(child.getId(), alves.getId())).isTrue();
    assertThat(links.existsByPatientIdAndDoctorId(child.getId(), silva.getId())).isFalse();

    // Sob a clínica B, o filtro de tenant esconde o vínculo e a paciente da clínica A.
    useClinic(clinicB.getId());
    assertThat(patients.findAllScopedForDoctor(alves.getId(), Pageable.unpaged())).isEmpty();
    assertThat(links.existsByPatientIdAndDoctorId(child.getId(), alves.getId())).isFalse();
  }

  private void useClinic(UUID clinicId) {
    em.getEntityManager()
        .unwrap(Session.class)
        .enableFilter(TenantContext.FILTER_NAME)
        .setParameter(TenantContext.PARAM_CLINIC_ID, clinicId);
  }
}
