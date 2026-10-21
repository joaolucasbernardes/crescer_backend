package br.com.crescer.backend.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.doctor.PatientDoctorService;
import br.com.crescer.backend.guardian.GuardianLinkService;
import br.com.crescer.backend.guardian.GuardianService;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.dto.CreateGuardianLinkRequest;
import br.com.crescer.backend.guardian.dto.CreateGuardianRequest;
import br.com.crescer.backend.guardian.dto.GuardianResponse;
import br.com.crescer.backend.patient.dto.CreatePatientRequest;
import br.com.crescer.backend.patient.dto.PrimaryGuardianRequest;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Arquivamento de paciente (soft delete): o prontuário nunca é destruído (P-05, guarda legal),
 * apenas inativado e restaurável. Verifica as transições de estado e as guardas de conflito.
 */
@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

  @Mock private PatientRepository patients;
  @Mock private ClinicRepository clinics;
  @Mock private PatientMapper mapper;
  @Mock private GuardianService guardians;
  @Mock private GuardianLinkService guardianLinks;
  @Mock private PatientDoctorService patientDoctors;
  @Mock private PatientAccessService patientAccess;
  @InjectMocks private PatientService service;

  private static final UUID PATIENT = UUID.randomUUID();

  private Patient patient() {
    return new Patient(
        new Clinic("Clínica"), "Ana Lima", LocalDate.of(2022, 1, 5), BiologicalSex.FEMALE);
  }

  @Test
  void createRegistersPatientWithGuardianAndConsent() {
    TenantContext.setClinicId(UUID.randomUUID());
    try {
      UUID guardianId = UUID.randomUUID();
      when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
      when(patients.save(any())).thenAnswer(inv -> inv.getArgument(0));
      when(guardians.create(any()))
          .thenReturn(
              new GuardianResponse(
                  guardianId, "Mãe da Ana", null, null, "11999990000", null, null, null));

      UUID doctorId = UUID.randomUUID();
      PrimaryGuardianRequest guardian =
          new PrimaryGuardianRequest(
              "Mãe da Ana", null, null, "11999990000", null, Relationship.MOTHER, "v1");
      service.create(
          new CreatePatientRequest(
              "Ana Lima",
              LocalDate.of(2022, 1, 5),
              BiologicalSex.FEMALE,
              List.of(doctorId),
              guardian));

      // O(s) médico(s) responsável(is) são vinculados na mesma operação (invariante ≥1 médico).
      verify(patientDoctors).linkAll(any(), eq(List.of(doctorId)), any());

      // O responsável é criado e o vínculo com consentimento é registrado na mesma operação
      // (RN-14).
      ArgumentCaptor<CreateGuardianRequest> guardianReq =
          ArgumentCaptor.forClass(CreateGuardianRequest.class);
      verify(guardians).create(guardianReq.capture());
      assertThat(guardianReq.getValue().phone()).isEqualTo("11999990000");

      ArgumentCaptor<CreateGuardianLinkRequest> linkReq =
          ArgumentCaptor.forClass(CreateGuardianLinkRequest.class);
      // Pela entidade, não pelo id: o cadastro não passa pela regra de acesso, porque quem cadastra
      // pode estar atribuindo a criança a outro médico.
      verify(guardianLinks).link(any(Patient.class), linkReq.capture());
      assertThat(linkReq.getValue().guardianId()).isEqualTo(guardianId);
      assertThat(linkReq.getValue().relationship()).isEqualTo(Relationship.MOTHER);
      assertThat(linkReq.getValue().consentTermVersion()).isEqualTo("v1");
    } finally {
      TenantContext.clear();
    }
  }

  @Test
  void archiveMarksPatientWithoutDestroyingIt() {
    Patient patient = patient();
    when(patients.findAnyScopedById(PATIENT)).thenReturn(Optional.of(patient));

    service.archive(PATIENT, "duplicado");

    assertThat(patient.isArchived()).isTrue();
    assertThat(patient.getArchivedReason()).isEqualTo("duplicado");
  }

  @Test
  void archiveRejectsAlreadyArchived() {
    Patient patient = patient();
    patient.archive(UUID.randomUUID(), null);
    when(patients.findAnyScopedById(PATIENT)).thenReturn(Optional.of(patient));

    assertConflict(() -> service.archive(PATIENT, null));
  }

  @Test
  void restoreReactivatesArchivedPatient() {
    Patient patient = patient();
    patient.archive(UUID.randomUUID(), "engano");
    when(patients.findAnyScopedById(PATIENT)).thenReturn(Optional.of(patient));

    service.restore(PATIENT);

    assertThat(patient.isArchived()).isFalse();
    assertThat(patient.getArchivedReason()).isNull();
  }

  @Test
  void restoreRejectsActivePatient() {
    when(patients.findAnyScopedById(PATIENT)).thenReturn(Optional.of(patient()));

    assertConflict(() -> service.restore(PATIENT));
  }

  @Test
  void archiveRejectsUnknownPatient() {
    when(patients.findAnyScopedById(PATIENT)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.archive(PATIENT, null))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  private static void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
  }
}
