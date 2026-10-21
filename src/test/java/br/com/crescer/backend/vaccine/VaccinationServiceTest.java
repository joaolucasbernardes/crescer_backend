package br.com.crescer.backend.vaccine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import java.time.Clock;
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
 * Exclusão de dose aplicada: registrar dose não é ato assinado e imutável, então um lançamento
 * errado precisa ser reversível. Busca escopada pelo paciente (P-06, anti-IDOR).
 */
@ExtendWith(MockitoExtension.class)
class VaccinationServiceTest {

  @Mock private AppliedVaccineRepository appliedVaccines;
  @Mock private PatientAccessService patientAccess;
  @Mock private ClinicRepository clinics;
  @Mock private VaccineSchedule schedule;
  @Mock private VaccinationStatusCalculator calculator;
  @Mock private Clock clock;
  @InjectMocks private VaccinationService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID DOSE = UUID.randomUUID();

  private Patient patient() {
    return new Patient(
        new Clinic("Clínica"), "Ana", LocalDate.of(2024, 1, 1), BiologicalSex.FEMALE);
  }

  @Test
  void deleteRemovesScopedDose() {
    Patient patient = patient();
    AppliedVaccine dose =
        new AppliedVaccine(
            new Clinic("Clínica"), patient, "BCG", 1, LocalDate.of(2024, 1, 5), null, null, null);
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient);
    when(appliedVaccines.findScoped(PATIENT, DOSE)).thenReturn(Optional.of(dose));

    service.delete(PATIENT, DOSE);

    verify(appliedVaccines).delete(dose);
  }

  @Test
  void deleteRejectsDoseOfAnotherPatient() {
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient());
    when(appliedVaccines.findScoped(PATIENT, DOSE)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.delete(PATIENT, DOSE))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }
}
