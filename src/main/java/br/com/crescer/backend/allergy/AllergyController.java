package br.com.crescer.backend.allergy;

import br.com.crescer.backend.allergy.dto.AllergyResponse;
import br.com.crescer.backend.allergy.dto.CreateAllergyRequest;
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
 * Alergias de um paciente. Conteúdo clínico: só o corpo clínico (médico/admin) acessa — a
 * secretaria não vê alergias/dose. Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/allergies")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class AllergyController {

  private final AllergyService service;

  public AllergyController(AllergyService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<AllergyResponse> create(
      @PathVariable UUID patientId, @Valid @RequestBody CreateAllergyRequest request) {
    AllergyResponse created = service.create(patientId, request);
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/allergies/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<AllergyResponse> list(@PathVariable UUID patientId) {
    return service.list(patientId);
  }

  @DeleteMapping("/{allergyId}")
  public ResponseEntity<Void> delete(@PathVariable UUID patientId, @PathVariable UUID allergyId) {
    service.delete(patientId, allergyId);
    return ResponseEntity.noContent().build();
  }
}
