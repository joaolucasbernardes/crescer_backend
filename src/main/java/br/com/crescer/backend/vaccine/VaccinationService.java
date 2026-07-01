package br.com.crescer.backend.vaccine;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.vaccine.dto.AppliedVaccineResponse;
import br.com.crescer.backend.vaccine.dto.RecordVaccineRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Registra doses aplicadas e calcula a situação vacinal da criança contra o calendário (RN-08/10).
 * Tudo escopado pela clínica do paciente (P-06).
 */
@Service
public class VaccinationService {

  private final AppliedVaccineRepository appliedVaccines;
  private final PatientRepository patients;
  private final ClinicRepository clinics;
  private final VaccineSchedule schedule;
  private final VaccinationStatusCalculator calculator;
  private final Clock clock;

  public VaccinationService(
      AppliedVaccineRepository appliedVaccines,
      PatientRepository patients,
      ClinicRepository clinics,
      VaccineSchedule schedule,
      VaccinationStatusCalculator calculator,
      Clock clock) {
    this.appliedVaccines = appliedVaccines;
    this.patients = patients;
    this.clinics = clinics;
    this.schedule = schedule;
    this.calculator = calculator;
    this.clock = clock;
  }

  @Transactional
  public AppliedVaccineResponse record(UUID patientId, RecordVaccineRequest request) {
    Patient patient = scopedPatient(patientId);
    if (appliedVaccines.existsByPatientIdAndVaccineCodeAndDoseNumber(
        patientId, request.vaccineCode(), request.doseNumber())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta dose já foi registrada.");
    }
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    AppliedVaccine applied =
        appliedVaccines.save(
            new AppliedVaccine(
                clinic,
                patient,
                request.vaccineCode(),
                request.doseNumber(),
                request.appliedOn(),
                request.lot(),
                request.manufacturer(),
                request.applicator()));
    return toResponse(applied);
  }

  /**
   * Exclui uma dose aplicada lançada por engano. Registrar dose não é ato assinado e imutável; o
   * erro precisa ser reversível. Escopado pelo paciente (P-06); a ação fica na auditoria. Ao
   * remover, a situação vacinal é recalculada (a dose deixa de constar como aplicada).
   */
  @Transactional
  public void delete(UUID patientId, UUID appliedVaccineId) {
    scopedPatient(patientId);
    AppliedVaccine dose =
        appliedVaccines
            .findScoped(patientId, appliedVaccineId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dose não encontrada."));
    appliedVaccines.delete(dose);
  }

  @Transactional(readOnly = true)
  public List<AppliedVaccineResponse> listApplied(UUID patientId) {
    scopedPatient(patientId);
    return appliedVaccines.findByPatient(patientId).stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public List<DoseStatusLine> status(UUID patientId) {
    Patient patient = scopedPatient(patientId);
    List<AppliedDoseRef> applied =
        appliedVaccines.findByPatient(patientId).stream()
            .map(v -> new AppliedDoseRef(v.getVaccineCode(), v.getDoseNumber(), v.getAppliedOn()))
            .toList();
    return calculator.compute(
        patient.getBirthDate(), LocalDate.now(clock), schedule.doses(), applied);
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private AppliedVaccineResponse toResponse(AppliedVaccine v) {
    return new AppliedVaccineResponse(
        v.getId(),
        v.getVaccineCode(),
        v.getDoseNumber(),
        v.getAppliedOn(),
        v.getLot(),
        v.getManufacturer(),
        v.getApplicator(),
        v.getCreatedAt());
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
