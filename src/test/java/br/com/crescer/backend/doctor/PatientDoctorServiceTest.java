package br.com.crescer.backend.doctor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Regras do vínculo paciente↔médico: a invariante "todo paciente tem ≥1 médico" (trava do último
 * médico), a rejeição de duplicidade e de usuários que não são médicos ativos.
 */
@ExtendWith(MockitoExtension.class)
class PatientDoctorServiceTest {

  @Mock private PatientDoctorLinkRepository links;
  @Mock private PatientAccessService patientAccess;
  @Mock private ClinicRepository clinics;
  @Mock private UserRepository users;
  @InjectMocks private PatientDoctorService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOCTOR = UUID.randomUUID();

  private static User doctor(Role... roles) {
    return new User(new Clinic("Clínica"), "Dra. Marta", "marta@c.com", "h", Set.of(roles));
  }

  private static Patient patient() {
    return new Patient(
        new Clinic("Clínica"), "Ana", LocalDate.of(2022, 1, 5), BiologicalSex.FEMALE);
  }

  @Test
  void unlinkRejectsRemovingTheLastDoctor() {
    PatientDoctorLink link =
        new PatientDoctorLink(new Clinic("C"), patient(), doctor(Role.MEDICO), Instant.now(), null);
    when(links.findScoped(PATIENT, DOCTOR)).thenReturn(Optional.of(link));
    when(links.countByPatientId(PATIENT)).thenReturn(1L);

    assertThatThrownBy(() -> service.unlink(PATIENT, DOCTOR))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    verify(links, never()).delete(any());
  }

  @Test
  void unlinkRemovesWhenNotTheLastDoctor() {
    PatientDoctorLink link =
        new PatientDoctorLink(new Clinic("C"), patient(), doctor(Role.MEDICO), Instant.now(), null);
    when(links.findScoped(PATIENT, DOCTOR)).thenReturn(Optional.of(link));
    when(links.countByPatientId(PATIENT)).thenReturn(2L);

    service.unlink(PATIENT, DOCTOR);

    verify(links).delete(link);
  }

  @Test
  void linkRejectsADuplicate() {
    TenantContext.setClinicId(UUID.randomUUID());
    try {
      when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient());
      when(users.findScopedById(eq(DOCTOR), any())).thenReturn(Optional.of(doctor(Role.MEDICO)));
      when(links.existsByPatientIdAndDoctorId(PATIENT, DOCTOR)).thenReturn(true);

      assertThatThrownBy(() -> service.link(PATIENT, DOCTOR))
          .isInstanceOfSatisfying(
              ResponseStatusException.class,
              ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
      verify(links, never()).save(any());
    } finally {
      TenantContext.clear();
    }
  }

  @Test
  void linkRejectsAUserThatIsNotADoctor() {
    TenantContext.setClinicId(UUID.randomUUID());
    try {
      when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient());
      when(users.findScopedById(eq(DOCTOR), any()))
          .thenReturn(Optional.of(doctor(Role.SECRETARIA)));

      assertThatThrownBy(() -> service.link(PATIENT, DOCTOR))
          .isInstanceOfSatisfying(
              ResponseStatusException.class,
              ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    } finally {
      TenantContext.clear();
    }
  }

  @Test
  void linkAllRejectsAnEmptyDoctorList() {
    assertThatThrownBy(() -> service.linkAll(patient(), List.of(), null))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
