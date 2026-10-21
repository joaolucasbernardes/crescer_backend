package br.com.crescer.backend.prescription;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.user.UserRepository;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Exclusão de prescrição (poder do ADMIN): escopada pelo paciente (P-06, anti-IDOR); a cascata
 * remove os itens. O gate de papel fica no controller.
 */
@ExtendWith(MockitoExtension.class)
class PrescriptionServiceTest {

  @Mock private PrescriptionRepository prescriptions;
  @Mock private PatientAccessService patientAccess;
  @Mock private ClinicRepository clinics;
  @Mock private UserRepository users;
  @InjectMocks private PrescriptionService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID PRESCRIPTION = UUID.randomUUID();

  private Patient patient() {
    return new Patient(
        new Clinic("Clínica"), "Ana", LocalDate.of(2024, 1, 1), BiologicalSex.FEMALE);
  }

  @Test
  void deleteRemovesScopedPrescription() {
    Patient patient = patient();
    Prescription prescription =
        new Prescription(new Clinic("Clínica"), patient, "obs", UUID.randomUUID());
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient);
    when(prescriptions.findScoped(PATIENT, PRESCRIPTION)).thenReturn(Optional.of(prescription));

    service.delete(PATIENT, PRESCRIPTION);

    verify(prescriptions).delete(prescription);
  }

  @Test
  void deleteRejectsPrescriptionOfAnotherPatient() {
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient());
    when(prescriptions.findScoped(PATIENT, PRESCRIPTION)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.delete(PATIENT, PRESCRIPTION))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }
}
