package br.com.crescer.backend.prescription;

import br.com.crescer.backend.prescription.dto.CreatePrescriptionRequest;
import br.com.crescer.backend.prescription.dto.PrescriptionResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Prescrições de um paciente. Conteúdo clínico: leitura só pelo corpo clínico (médico/admin) — a
 * secretaria não vê prescrições; emissão apenas pelo médico (RN-03). Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/prescriptions")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class PrescriptionController {

  private final PrescriptionService service;

  public PrescriptionController(PrescriptionService service) {
    this.service = service;
  }

  @PostMapping
  @PreAuthorize("hasRole('MEDICO')")
  public ResponseEntity<PrescriptionResponse> create(
      @PathVariable UUID patientId,
      @Valid @RequestBody CreatePrescriptionRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    PrescriptionResponse created =
        service.create(patientId, request, UUID.fromString(jwt.getSubject()));
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/prescriptions/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<PrescriptionResponse> list(@PathVariable UUID patientId) {
    return service.list(patientId);
  }

  @GetMapping("/{prescriptionId}")
  public PrescriptionResponse get(@PathVariable UUID patientId, @PathVariable UUID prescriptionId) {
    return service.get(patientId, prescriptionId);
  }

  /** Exclui uma prescrição emitida por engano. Poder exclusivo do ADMIN (RN-18). */
  @DeleteMapping("/{prescriptionId}")
  @PreAuthorize("hasRole('ADMIN')")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable UUID patientId, @PathVariable UUID prescriptionId) {
    service.delete(patientId, prescriptionId);
  }
}
