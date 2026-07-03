package br.com.crescer.backend.growth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.growth.dto.CreateMeasurementRequest;
import br.com.crescer.backend.growth.lms.GrowthClassification;
import br.com.crescer.backend.growth.lms.LmsCalculator;
import br.com.crescer.backend.growth.lms.WhoGrowthReference;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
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
 * Correção e exclusão de medidas: o erro de digitação (ex.: 2500 no lugar de 25) precisa ser
 * editável, recalculando a curva, e a busca é escopada pelo paciente para evitar IDOR (P-06).
 */
@ExtendWith(MockitoExtension.class)
class MeasurementServiceTest {

  @Mock private MeasurementRepository measurements;
  @Mock private PatientRepository patients;
  @Mock private ClinicRepository clinics;
  @Mock private WhoGrowthReference reference;
  @Mock private LmsCalculator calculator;
  @InjectMocks private MeasurementService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID MEASURE = UUID.randomUUID();

  private Patient patient() {
    return new Patient(
        new Clinic("Clínica"), "Ana", LocalDate.of(2022, 1, 1), BiologicalSex.FEMALE);
  }

  private Measurement weightOf(String value) {
    return new Measurement(
        new Clinic("Clínica"),
        patient(),
        MeasurementType.WEIGHT,
        new BigDecimal(value),
        LocalDate.of(2023, 1, 1),
        365,
        MeasurementOrigin.CLINIC);
  }

  private Measurement heightOf(String value) {
    return new Measurement(
        new Clinic("Clínica"),
        patient(),
        MeasurementType.HEIGHT,
        new BigDecimal(value),
        LocalDate.of(2023, 1, 1),
        365,
        MeasurementOrigin.CLINIC);
  }

  private static CreateMeasurementRequest weightRequest(String value) {
    return new CreateMeasurementRequest(
        MeasurementType.WEIGHT, new BigDecimal(value), LocalDate.of(2023, 1, 1), null);
  }

  @Test
  void updateCorrectsValueAndRecomputesCurve() {
    Measurement measurement = weightOf("2500");
    measurement.applyGrowth(8.0, 99.9, GrowthClassification.ALERT_HIGH);
    when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient()));
    when(measurements.findScoped(PATIENT, MEASURE)).thenReturn(Optional.of(measurement));
    when(reference.lmsFor(any(), any(), anyInt())).thenReturn(Optional.empty());

    service.update(PATIENT, MEASURE, weightRequest("25.5"));

    assertThat(measurement.getValue()).isEqualByComparingTo("25.5");
    // Sem referência para a idade, o cálculo antigo é zerado — não fica preso ao valor anterior.
    assertThat(measurement.getZScore()).isNull();
    assertThat(measurement.getClassification()).isNull();
  }

  @Test
  void deleteRemovesScopedMeasurement() {
    Measurement measurement = weightOf("25");
    when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient()));
    when(measurements.findScoped(PATIENT, MEASURE)).thenReturn(Optional.of(measurement));

    service.delete(PATIENT, MEASURE);

    verify(measurements).delete(measurement);
  }

  @Test
  void updateRejectsMeasurementOfAnotherPatient() {
    when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient()));
    when(measurements.findScoped(PATIENT, MEASURE)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.update(PATIENT, MEASURE, weightRequest("25")))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void createRejectsBmiBecauseItIsDerived() {
    CreateMeasurementRequest bmi =
        new CreateMeasurementRequest(
            MeasurementType.BMI, new BigDecimal("16"), LocalDate.of(2023, 1, 1), null);

    assertThatThrownBy(() -> service.create(PATIENT, bmi))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void createRejectsImplausibleHeight() {
    // 0,32 cm é erro de unidade (0,32 m): fora da faixa, deve ser recusado antes de virar medida.
    CreateMeasurementRequest tinyHeight =
        new CreateMeasurementRequest(
            MeasurementType.HEIGHT, new BigDecimal("0.32"), LocalDate.of(2023, 1, 1), null);

    assertThatThrownBy(() -> service.create(PATIENT, tinyHeight))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  @Test
  void bmiSeriesPairsWeightAndHeightOfSameDate() {
    when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient()));
    when(measurements.findSeries(PATIENT, MeasurementType.HEIGHT))
        .thenReturn(List.of(heightOf("100")));
    when(measurements.findSeries(PATIENT, MeasurementType.WEIGHT))
        .thenReturn(List.of(weightOf("16")));
    when(reference.lmsFor(any(), any(), anyInt())).thenReturn(Optional.empty());

    var series = service.series(PATIENT, MeasurementType.BMI);

    // IMC = 16 kg / (1,00 m)² = 16,00.
    assertThat(series)
        .singleElement()
        .satisfies(
            p -> {
              assertThat(p.type()).isEqualTo(MeasurementType.BMI);
              assertThat(p.value()).isEqualByComparingTo("16.00");
              assertThat(p.measuredOn()).isEqualTo(LocalDate.of(2023, 1, 1));
            });
  }

  @Test
  void bmiSeriesSkipsWeightWithoutMatchingHeight() {
    when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient()));
    when(measurements.findSeries(PATIENT, MeasurementType.HEIGHT)).thenReturn(List.of());
    when(measurements.findSeries(PATIENT, MeasurementType.WEIGHT))
        .thenReturn(List.of(weightOf("16")));

    assertThat(service.series(PATIENT, MeasurementType.BMI)).isEmpty();
  }
}
