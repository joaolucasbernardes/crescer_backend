package br.com.crescer.backend.vaccine;

import br.com.crescer.backend.vaccine.dto.AppliedVaccineResponse;
import br.com.crescer.backend.vaccine.dto.RecordVaccineRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Vacinas de um paciente: registro de doses e painel de situação vacinal (RN-08/10). Aninhado sob o
 * paciente; acesso restrito à equipe da clínica (RN-18) e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/vaccines")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class VaccinationController {

  private final VaccinationService service;

  public VaccinationController(VaccinationService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<AppliedVaccineResponse> record(
      @PathVariable UUID patientId, @Valid @RequestBody RecordVaccineRequest request) {
    AppliedVaccineResponse created = service.record(patientId, request);
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/vaccines/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<AppliedVaccineResponse> listApplied(@PathVariable UUID patientId) {
    return service.listApplied(patientId);
  }

  /** Painel de situação: para cada dose do calendário, em dia / a fazer / atrasada. */
  @GetMapping("/status")
  public List<DoseStatusLine> status(@PathVariable UUID patientId) {
    return service.status(patientId);
  }
}
