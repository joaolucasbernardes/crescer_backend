package br.com.crescer.backend.growth;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.growth.dto.CreateMeasurementRequest;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse.CurvePoint;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse.PercentileLine;
import br.com.crescer.backend.growth.dto.MeasurementResponse;
import br.com.crescer.backend.growth.lms.GrowthResult;
import br.com.crescer.backend.growth.lms.LmsCalculator;
import br.com.crescer.backend.growth.lms.LmsParameters;
import br.com.crescer.backend.growth.lms.WhoGrowthReference;
import br.com.crescer.backend.growth.lms.WhoGrowthReference.AgeLms;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Registra medidas e as plota na curva da OMS (RN-05/06/07). A idade exata em dias é derivada do
 * nascimento; havendo referência LMS para a idade, calcula z-score, percentil e a sinalização (sem
 * diagnosticar). Tudo escopado pela clínica do paciente (P-06).
 */
@Service
public class MeasurementService {

  private final MeasurementRepository measurements;
  private final PatientRepository patients;
  private final ClinicRepository clinics;
  private final WhoGrowthReference reference;
  private final LmsCalculator calculator;

  public MeasurementService(
      MeasurementRepository measurements,
      PatientRepository patients,
      ClinicRepository clinics,
      WhoGrowthReference reference,
      LmsCalculator calculator) {
    this.measurements = measurements;
    this.patients = patients;
    this.clinics = clinics;
    this.reference = reference;
    this.calculator = calculator;
  }

  @Transactional
  public MeasurementResponse create(UUID patientId, CreateMeasurementRequest request) {
    Patient patient = scopedPatient(patientId);
    int ageDays = ageInDays(patient, request);
    Clinic clinic = clinics.getReferenceById(currentClinicId());

    MeasurementOrigin origin =
        request.origin() == null ? MeasurementOrigin.CLINIC : request.origin();
    Measurement measurement =
        new Measurement(
            clinic,
            patient,
            request.type(),
            request.value(),
            request.measuredOn(),
            ageDays,
            origin);

    applyGrowth(patient, measurement);
    return toResponse(measurements.save(measurement));
  }

  @Transactional(readOnly = true)
  public List<MeasurementResponse> series(UUID patientId, MeasurementType type) {
    scopedPatient(patientId);
    return measurements.findSeries(patientId, type).stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public List<MeasurementResponse> list(UUID patientId) {
    scopedPatient(patientId);
    return measurements.findByPatient(patientId).stream().map(this::toResponse).toList();
  }

  /** Percentis padrão das curvas da OMS e o escore-z correspondente a cada um. */
  private record Percentile(int label, double zScore) {}

  private static final List<Percentile> PERCENTILES =
      List.of(
          new Percentile(3, -1.880_79),
          new Percentile(15, -1.036_43),
          new Percentile(50, 0.0),
          new Percentile(85, 1.036_43),
          new Percentile(97, 1.880_79));

  /**
   * Curva de referência da OMS para o tipo de medida, no sexo do paciente: cada linha de percentil
   * é o valor que corresponde àquele z em cada idade tabelada (RN-05). Escopada por clínica (P-06).
   */
  @Transactional(readOnly = true)
  public GrowthCurveResponse referenceCurve(UUID patientId, MeasurementType type) {
    Patient patient = scopedPatient(patientId);
    BiologicalSex sex = patient.getSex();
    List<AgeLms> points = reference.pointsFor(type.indicator(), sex);

    List<PercentileLine> lines = new ArrayList<>(PERCENTILES.size());
    for (Percentile p : PERCENTILES) {
      List<CurvePoint> curve =
          points.stream()
              .map(
                  pt ->
                      new CurvePoint(
                          pt.ageDays(), round(calculator.valueForZ(p.zScore(), pt.lms()))))
              .toList();
      lines.add(new PercentileLine(p.label(), curve));
    }
    return new GrowthCurveResponse(type, sex, lines);
  }

  private static double round(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }

  private void applyGrowth(Patient patient, Measurement measurement) {
    Optional<LmsParameters> lms =
        reference.lmsFor(
            measurement.getType().indicator(), patient.getSex(), measurement.getAgeDays());
    if (lms.isEmpty()) {
      return; // sem referência para a idade: guarda a medida sem z-score (RN-05 não bloqueia)
    }
    GrowthResult result = calculator.evaluate(measurement.getValue().doubleValue(), lms.get());
    measurement.applyGrowth(result.zScore(), result.percentile(), result.classification());
  }

  private int ageInDays(Patient patient, CreateMeasurementRequest request) {
    long days = ChronoUnit.DAYS.between(patient.getBirthDate(), request.measuredOn());
    if (days < 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A data da medida é anterior ao nascimento.");
    }
    return (int) days;
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private MeasurementResponse toResponse(Measurement m) {
    return new MeasurementResponse(
        m.getId(),
        m.getType(),
        m.getValue(),
        m.getMeasuredOn(),
        m.getAgeDays(),
        m.getZScore(),
        m.getPercentile(),
        m.getClassification(),
        m.getOrigin(),
        m.getCreatedAt());
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
