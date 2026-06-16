package br.com.crescer.backend.evolution;

import br.com.crescer.backend.evolution.dto.AddendumRequest;
import br.com.crescer.backend.evolution.dto.AddendumResponse;
import br.com.crescer.backend.evolution.dto.EvolutionContentRequest;
import br.com.crescer.backend.evolution.dto.EvolutionResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Evoluções clínicas de uma consulta. Leitura para a equipe clínica; escrita, assinatura e adendos
 * apenas para o médico (RN-03). Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/consultations/{consultationId}/evolutions")
@PreAuthorize("hasAnyRole('MEDICO', 'ADMIN')")
public class EvolutionController {

  // Só o médico escreve, assina e adiciona adendos (RN-03).
  private static final String DOCTOR_ONLY = "hasRole('MEDICO')";

  private final EvolutionService service;

  public EvolutionController(EvolutionService service) {
    this.service = service;
  }

  @PostMapping
  @PreAuthorize(DOCTOR_ONLY)
  public ResponseEntity<EvolutionResponse> create(
      @PathVariable UUID patientId,
      @PathVariable UUID consultationId,
      @Valid @RequestBody EvolutionContentRequest request) {
    EvolutionResponse created = service.create(patientId, consultationId, request.content());
    return ResponseEntity.created(location(patientId, consultationId, created.id())).body(created);
  }

  @GetMapping
  public List<EvolutionResponse> list(
      @PathVariable UUID patientId, @PathVariable UUID consultationId) {
    return service.list(patientId, consultationId);
  }

  @GetMapping("/{evolutionId}")
  public EvolutionResponse get(
      @PathVariable UUID patientId,
      @PathVariable UUID consultationId,
      @PathVariable UUID evolutionId) {
    return service.get(patientId, consultationId, evolutionId);
  }

  @PutMapping("/{evolutionId}")
  @PreAuthorize(DOCTOR_ONLY)
  public EvolutionResponse updateDraft(
      @PathVariable UUID patientId,
      @PathVariable UUID consultationId,
      @PathVariable UUID evolutionId,
      @Valid @RequestBody EvolutionContentRequest request) {
    return service.updateDraft(patientId, consultationId, evolutionId, request.content());
  }

  @PostMapping("/{evolutionId}/sign")
  @PreAuthorize(DOCTOR_ONLY)
  public EvolutionResponse sign(
      @PathVariable UUID patientId,
      @PathVariable UUID consultationId,
      @PathVariable UUID evolutionId,
      @AuthenticationPrincipal Jwt jwt) {
    return service.sign(patientId, consultationId, evolutionId, doctorId(jwt));
  }

  @PostMapping("/{evolutionId}/addenda")
  @PreAuthorize(DOCTOR_ONLY)
  public ResponseEntity<AddendumResponse> addAddendum(
      @PathVariable UUID patientId,
      @PathVariable UUID consultationId,
      @PathVariable UUID evolutionId,
      @Valid @RequestBody AddendumRequest request,
      @AuthenticationPrincipal Jwt jwt) {
    AddendumResponse created =
        service.addAddendum(
            patientId, consultationId, evolutionId, request.content(), doctorId(jwt));
    return ResponseEntity.ok(created);
  }

  private static UUID doctorId(Jwt jwt) {
    return UUID.fromString(jwt.getSubject());
  }

  private static URI location(UUID patientId, UUID consultationId, UUID evolutionId) {
    return URI.create(
        "/api/v1/patients/"
            + patientId
            + "/consultations/"
            + consultationId
            + "/evolutions/"
            + evolutionId);
  }
}
