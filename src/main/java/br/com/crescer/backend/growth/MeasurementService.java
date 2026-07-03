package br.com.crescer.backend.growth;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.growth.dto.CreateMeasurementRequest;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse.CurvePoint;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse.PercentileLine;
import br.com.crescer.backend.growth.dto.MeasurementResponse;
import br.com.crescer.backend.growth.lms.GrowthClassification;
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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    validateInput(request.type(), request.value());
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

    recomputeGrowth(patient, measurement);
    return toResponse(measurements.save(measurement));
  }

  /**
   * Corrige uma medida lançada com erro (ex.: peso digitado como 2500 em vez de 25). Recalcula a
   * idade na data e o resultado na curva. Escopado pelo paciente para evitar IDOR (P-06); a
   * alteração fica registrada na auditoria pelo filtro de acesso.
   */
  @Transactional
  public MeasurementResponse update(
      UUID patientId, UUID measurementId, CreateMeasurementRequest request) {
    validateInput(request.type(), request.value());
    Patient patient = scopedPatient(patientId);
    Measurement measurement = scopedMeasurement(patientId, measurementId);
    int ageDays = ageInDays(patient, request);
    measurement.correct(request.type(), request.value(), request.measuredOn(), ageDays);
    recomputeGrowth(patient, measurement);
    return toResponse(measurement);
  }

  /** Remove uma medida lançada por engano. Escopada pelo paciente (P-06). */
  @Transactional
  public void delete(UUID patientId, UUID measurementId) {
    scopedPatient(patientId);
    measurements.delete(scopedMeasurement(patientId, measurementId));
  }

  @Transactional(readOnly = true)
  public List<MeasurementResponse> series(UUID patientId, MeasurementType type) {
    Patient patient = scopedPatient(patientId);
    if (type == MeasurementType.BMI) {
      return bmiSeries(patientId, patient);
    }
    return measurements.findSeries(patientId, type).stream().map(this::toResponse).toList();
  }

  /**
   * Série de IMC derivada: pareia peso e estatura da mesma data e calcula IMC = peso ÷ altura²
   * (altura em metros). Nunca é digitado nem persistido — só existe onde há os dois lados. Cada
   * ponto é plotado na curva OMS de IMC-para-idade, reusando a mesma maquinaria LMS (RN-05/06/07).
   */
  private List<MeasurementResponse> bmiSeries(UUID patientId, Patient patient) {
    Map<LocalDate, Measurement> heights = new HashMap<>();
    for (Measurement h : measurements.findSeries(patientId, MeasurementType.HEIGHT)) {
      heights.put(h.getMeasuredOn(), h);
    }
    List<MeasurementResponse> series = new ArrayList<>();
    for (Measurement w : measurements.findSeries(patientId, MeasurementType.WEIGHT)) {
      Measurement h = heights.get(w.getMeasuredOn());
      if (h == null) {
        continue;
      }
      double heightMeters = h.getValue().doubleValue() / 100.0;
      if (heightMeters <= 0) {
        continue;
      }
      double bmi = w.getValue().doubleValue() / (heightMeters * heightMeters);
      BigDecimal value = BigDecimal.valueOf(bmi).setScale(2, RoundingMode.HALF_UP);
      series.add(bmiPoint(patient, w, value, bmi));
    }
    series.sort(Comparator.comparing(MeasurementResponse::measuredOn));
    return series;
  }

  /** Monta o ponto de IMC herdando data/idade/origem do peso e plotando na curva de IMC. */
  private MeasurementResponse bmiPoint(
      Patient patient, Measurement weight, BigDecimal value, double bmi) {
    Double zScore = null;
    Double percentile = null;
    GrowthClassification classification = null;
    Optional<LmsParameters> lms =
        reference.lmsFor(MeasurementType.BMI.indicator(), patient.getSex(), weight.getAgeDays());
    if (lms.isPresent()) {
      GrowthResult result = calculator.evaluate(bmi, lms.get());
      zScore = result.zScore();
      percentile = result.percentile();
      classification = result.classification();
    }
    return new MeasurementResponse(
        weight.getId(),
        MeasurementType.BMI,
        value,
        weight.getMeasuredOn(),
        weight.getAgeDays(),
        zScore,
        percentile,
        classification,
        weight.getOrigin(),
        weight.getCreatedAt());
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

  /**
   * (Re)calcula z-score/percentil/classificação na curva da OMS. Sem referência para a idade, zera
   * o resultado (RN-05 não bloqueia) — importante na correção, para não deixar um cálculo antigo
   * preso a um valor que mudou.
   */
  private void recomputeGrowth(Patient patient, Measurement measurement) {
    Optional<LmsParameters> lms =
        reference.lmsFor(
            measurement.getType().indicator(), patient.getSex(), measurement.getAgeDays());
    if (lms.isEmpty()) {
      measurement.applyGrowth(null, null, null);
      return;
    }
    GrowthResult result = calculator.evaluate(measurement.getValue().doubleValue(), lms.get());
    measurement.applyGrowth(result.zScore(), result.percentile(), result.classification());
  }

  /**
   * Barra o que não pode ser lançado à mão: o IMC (derivado) e valores fisicamente impossíveis
   * (ex.: estatura de 0,32 cm por erro de unidade). As faixas são generosas de propósito — só pegam
   * o absurdo, que além de sujar a curva explodiria o IMC (A06/insecure design).
   */
  private static void validateInput(MeasurementType type, BigDecimal value) {
    if (type == MeasurementType.BMI) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "O IMC é calculado automaticamente a partir do peso e da estatura.");
    }
    double v = value.doubleValue();
    boolean plausible =
        switch (type) {
          case WEIGHT -> v >= 0.2 && v <= 300; // kg
          case HEIGHT -> v >= 15 && v <= 230; // cm
          case HEAD_CIRCUMFERENCE -> v >= 15 && v <= 70; // cm
          case BMI -> false; // já barrado acima
        };
    if (!plausible) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "Valor fora da faixa plausível. Confira a unidade: peso em kg, estatura e perímetro"
              + " cefálico em cm.");
    }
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

  private Measurement scopedMeasurement(UUID patientId, UUID measurementId) {
    return measurements
        .findScoped(patientId, measurementId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Medida não encontrada."));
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
