package br.com.crescer.backend.milestone;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.milestone.dto.AchievedMilestoneResponse;
import br.com.crescer.backend.milestone.dto.RecordMilestoneRequest;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Registra marcos atingidos e calcula a situação de desenvolvimento contra o catálogo (sinalização
 * de atenção, sem diagnosticar). Escopado pela clínica do paciente (P-06).
 */
@Service
public class MilestoneService {

  private final AchievedMilestoneRepository achieved;
  private final PatientRepository patients;
  private final ClinicRepository clinics;
  private final MilestoneCatalog catalog;
  private final MilestoneStatusCalculator calculator;
  private final Clock clock;

  public MilestoneService(
      AchievedMilestoneRepository achieved,
      PatientRepository patients,
      ClinicRepository clinics,
      MilestoneCatalog catalog,
      MilestoneStatusCalculator calculator,
      Clock clock) {
    this.achieved = achieved;
    this.patients = patients;
    this.clinics = clinics;
    this.catalog = catalog;
    this.calculator = calculator;
    this.clock = clock;
  }

  @Transactional
  public AchievedMilestoneResponse record(UUID patientId, RecordMilestoneRequest request) {
    Patient patient = scopedPatient(patientId);
    requireKnownMilestone(request.milestoneCode());
    if (achieved.existsByPatientIdAndMilestoneCode(patientId, request.milestoneCode())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Este marco já foi registrado.");
    }
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    AchievedMilestone saved =
        achieved.save(
            new AchievedMilestone(clinic, patient, request.milestoneCode(), request.achievedOn()));
    return toResponse(saved);
  }

  /**
   * Desmarca um marco atingido (reverte o registro). Marcar não é ato assinado e imutável; um
   * clique errado precisa ser reversível. Escopado pelo paciente (P-06); a ação fica na auditoria.
   */
  @Transactional
  public void unrecord(UUID patientId, String code) {
    scopedPatient(patientId);
    AchievedMilestone milestone =
        achieved
            .findScoped(patientId, code)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Este marco não está registrado."));
    achieved.delete(milestone);
  }

  @Transactional(readOnly = true)
  public List<AchievedMilestoneResponse> listAchieved(UUID patientId) {
    scopedPatient(patientId);
    return achieved.findByPatient(patientId).stream().map(MilestoneService::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public List<MilestoneStatusLine> status(UUID patientId) {
    Patient patient = scopedPatient(patientId);
    int ageDays = (int) ChronoUnit.DAYS.between(patient.getBirthDate(), LocalDate.now(clock));
    List<AchievedMilestoneRef> refs =
        achieved.findByPatient(patientId).stream()
            .map(m -> new AchievedMilestoneRef(m.getMilestoneCode(), m.getAchievedOn()))
            .toList();
    return calculator.compute(ageDays, catalog.milestones(), refs);
  }

  private void requireKnownMilestone(String code) {
    boolean known = catalog.milestones().stream().anyMatch(m -> m.code().equals(code));
    if (!known) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Marco desconhecido: " + code);
    }
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private static AchievedMilestoneResponse toResponse(AchievedMilestone m) {
    return new AchievedMilestoneResponse(
        m.getId(), m.getMilestoneCode(), m.getAchievedOn(), m.getCreatedAt());
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
