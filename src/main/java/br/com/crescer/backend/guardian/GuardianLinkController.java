package br.com.crescer.backend.guardian;

import br.com.crescer.backend.guardian.dto.CreateGuardianLinkRequest;
import br.com.crescer.backend.guardian.dto.GuardianLinkResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Vínculos responsável↔criança de um paciente, com consentimento (RN-14). Aninhado sob o paciente;
 * acesso restrito à equipe da clínica (RN-18) e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/guardians")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class GuardianLinkController {

  private final GuardianLinkService service;

  public GuardianLinkController(GuardianLinkService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<GuardianLinkResponse> link(
      @PathVariable UUID patientId, @Valid @RequestBody CreateGuardianLinkRequest request) {
    GuardianLinkResponse created = service.link(patientId, request);
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/guardians/" + created.guardianId()))
        .body(created);
  }

  @GetMapping
  public List<GuardianLinkResponse> list(@PathVariable UUID patientId) {
    return service.listByPatient(patientId);
  }

  @DeleteMapping("/{guardianId}")
  public ResponseEntity<Void> unlink(@PathVariable UUID patientId, @PathVariable UUID guardianId) {
    service.unlink(patientId, guardianId);
    return ResponseEntity.noContent().build();
  }
}
