package br.com.crescer.backend.dose;

import br.com.crescer.backend.allergy.AllergyService;
import br.com.crescer.backend.dose.dto.DoseCalculationRequest;
import br.com.crescer.backend.dose.dto.DoseCalculationResponse;
import br.com.crescer.backend.growth.Measurement;
import br.com.crescer.backend.growth.MeasurementRepository;
import br.com.crescer.backend.growth.MeasurementType;
import br.com.crescer.backend.patient.PatientRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Calcula a dose por peso de um paciente (RN-11/12): exige um peso recente (do contrário recusa),
 * aplica o teto de segurança e devolve as alergias para alertar o prescritor. Escopado por clínica
 * (P-06).
 */
@Service
public class DoseCalculationService {

  /** Janela em que o peso é considerado recente o bastante para calcular dose (RN-11). */
  private static final int RECENT_WEIGHT_DAYS = 90;

  private final PatientRepository patients;
  private final MeasurementRepository measurements;
  private final AllergyService allergies;
  private final DoseCalculator calculator;
  private final Clock clock;

  public DoseCalculationService(
      PatientRepository patients,
      MeasurementRepository measurements,
      AllergyService allergies,
      DoseCalculator calculator,
      Clock clock) {
    this.patients = patients;
    this.measurements = measurements;
    this.allergies = allergies;
    this.calculator = calculator;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public DoseCalculationResponse calculate(UUID patientId, DoseCalculationRequest request) {
    requireScopedPatient(patientId);
    Measurement weight = recentWeight(patientId);

    DoseResult result =
        calculator.calculate(weight.getValue(), request.mgPerKg(), request.maxSingleDoseMg());

    return new DoseCalculationResponse(
        request.medicationName(),
        weight.getValue(),
        weight.getMeasuredOn(),
        request.mgPerKg(),
        request.maxSingleDoseMg(),
        result.recommendedDoseMg(),
        result.ceilingApplied(),
        allergies.list(patientId));
  }

  private Measurement recentWeight(UUID patientId) {
    List<Measurement> series = measurements.findSeries(patientId, MeasurementType.WEIGHT);
    if (series.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          "Registre um peso recente do paciente para calcular a dose.");
    }
    Measurement latest = series.get(series.size() - 1);
    LocalDate cutoff = LocalDate.now(clock).minusDays(RECENT_WEIGHT_DAYS);
    if (latest.getMeasuredOn().isBefore(cutoff)) {
      throw new ResponseStatusException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          "O peso mais recente está desatualizado; registre um novo para calcular a dose.");
    }
    return latest;
  }

  private void requireScopedPatient(UUID patientId) {
    patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }
}
