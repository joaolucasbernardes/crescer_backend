package br.com.crescer.backend.guardian.record;

import br.com.crescer.backend.growth.MeasurementService;
import br.com.crescer.backend.growth.MeasurementType;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse;
import br.com.crescer.backend.growth.dto.MeasurementResponse;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.record.dto.GuardianChildResponse;
import br.com.crescer.backend.milestone.MilestoneService;
import br.com.crescer.backend.milestone.MilestoneStatusLine;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.vaccine.DoseStatusLine;
import br.com.crescer.backend.vaccine.VaccinationService;
import br.com.crescer.backend.vaccine.dto.AppliedVaccineResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Caderneta da criança para o app da família (somente leitura): filhos vinculados, curva de
 * crescimento, situação vacinal e marcos do desenvolvimento. Reaproveita a lógica de domínio do
 * médico, trocando a autorização de clínica→médico por responsável→vínculo (P-06/RN-16): cada
 * acesso passa pelo {@link GuardianAccessGuard} antes de tocar em qualquer dado da criança.
 */
@RestController
@RequestMapping("/api/v1/guardian")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianRecordController {

  private final GuardianAccessGuard guard;
  private final MeasurementService measurementService;
  private final VaccinationService vaccinationService;
  private final MilestoneService milestoneService;

  public GuardianRecordController(
      GuardianAccessGuard guard,
      MeasurementService measurementService,
      VaccinationService vaccinationService,
      MilestoneService milestoneService) {
    this.guard = guard;
    this.measurementService = measurementService;
    this.vaccinationService = vaccinationService;
    this.milestoneService = milestoneService;
  }

  /** Filhos vinculados ao responsável — tela inicial do app. */
  @GetMapping("/children")
  public List<GuardianChildResponse> children() {
    return guard.linkedChildren(currentAccountId()).stream()
        .map(GuardianChildResponse::of)
        .toList();
  }

  /** Medidas da criança; com {@code type}, a série daquele indicador (dados da curva). */
  @GetMapping("/children/{patientId}/measurements")
  public List<MeasurementResponse> measurements(
      @PathVariable UUID patientId, @RequestParam(required = false) MeasurementType type) {
    requireChild(patientId);
    return type == null
        ? measurementService.list(patientId)
        : measurementService.series(patientId, type);
  }

  /** Linhas de percentil da OMS para o indicador, no sexo da criança. */
  @GetMapping("/children/{patientId}/growth/reference")
  public GrowthCurveResponse growthReference(
      @PathVariable UUID patientId, @RequestParam MeasurementType type) {
    requireChild(patientId);
    return measurementService.referenceCurve(patientId, type);
  }

  /** Doses já aplicadas registradas para a criança. */
  @GetMapping("/children/{patientId}/vaccines")
  public List<AppliedVaccineResponse> appliedVaccines(@PathVariable UUID patientId) {
    requireChild(patientId);
    return vaccinationService.listApplied(patientId);
  }

  /** Situação vacinal contra o calendário (em dia, próximas, atrasadas). */
  @GetMapping("/children/{patientId}/vaccines/status")
  public List<DoseStatusLine> vaccineStatus(@PathVariable UUID patientId) {
    requireChild(patientId);
    return vaccinationService.status(patientId);
  }

  /** Situação de desenvolvimento contra o catálogo de marcos. */
  @GetMapping("/children/{patientId}/milestones/status")
  public List<MilestoneStatusLine> milestoneStatus(@PathVariable UUID patientId) {
    requireChild(patientId);
    return milestoneService.status(patientId);
  }

  private void requireChild(UUID patientId) {
    guard.requireLinkedPatient(currentAccountId(), patientId);
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
