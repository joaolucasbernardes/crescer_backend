package br.com.crescer.backend.milestone;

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
 * Desmarcar marco: registrar um marco não é ato assinado e imutável, então um clique errado precisa
 * ser reversível. Busca escopada pelo paciente (P-06).
 */
@ExtendWith(MockitoExtension.class)
class MilestoneServiceTest {

  @Mock private AchievedMilestoneRepository achieved;
  @Mock private PatientAccessService patientAccess;
  @Mock private ClinicRepository clinics;
  @Mock private MilestoneCatalog catalog;
  @Mock private MilestoneStatusCalculator calculator;
  @Mock private Clock clock;
  @InjectMocks private MilestoneService service;

  private static final UUID PATIENT = UUID.randomUUID();

  private Patient patient() {
    return new Patient(
        new Clinic("Clínica"), "Ana", LocalDate.of(2024, 1, 1), BiologicalSex.FEMALE);
  }

  @Test
  void unrecordRemovesAchievedMilestone() {
    Patient patient = patient();
    AchievedMilestone milestone =
        new AchievedMilestone(new Clinic("Clínica"), patient, "SMILE", LocalDate.of(2024, 3, 1));
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient);
    when(achieved.findScoped(PATIENT, "SMILE")).thenReturn(Optional.of(milestone));

    service.unrecord(PATIENT, "SMILE");

    verify(achieved).delete(milestone);
  }

  @Test
  void unrecordRejectsMilestoneNotRecorded() {
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient());
    when(achieved.findScoped(PATIENT, "WALK")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.unrecord(PATIENT, "WALK"))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }
}
