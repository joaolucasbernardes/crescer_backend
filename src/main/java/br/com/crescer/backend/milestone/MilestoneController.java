package br.com.crescer.backend.milestone;

import br.com.crescer.backend.milestone.dto.AchievedMilestoneResponse;
import br.com.crescer.backend.milestone.dto.RecordMilestoneRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Marcos do desenvolvimento de um paciente: registro e painel de situação (sinalização de atenção).
 * Aninhado sob o paciente; restrito à equipe clínica (RN-18) e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/milestones")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class MilestoneController {

  private final MilestoneService service;

  public MilestoneController(MilestoneService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<AchievedMilestoneResponse> record(
      @PathVariable UUID patientId, @Valid @RequestBody RecordMilestoneRequest request) {
    AchievedMilestoneResponse created = service.record(patientId, request);
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/milestones/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<AchievedMilestoneResponse> listAchieved(@PathVariable UUID patientId) {
    return service.listAchieved(patientId);
  }

  /** Desmarca um marco atingido (reverte um clique errado). */
  @DeleteMapping("/{milestoneCode}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void unrecord(@PathVariable UUID patientId, @PathVariable String milestoneCode) {
    service.unrecord(patientId, milestoneCode);
  }

  /** Painel de situação: para cada marco, atingido / no esperado / atenção. */
  @GetMapping("/status")
  public List<MilestoneStatusLine> status(@PathVariable UUID patientId) {
    return service.status(patientId);
  }
}
