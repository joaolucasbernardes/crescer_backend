package br.com.crescer.backend.consultation;

import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.consultation.dto.ConsultationResponse;
import br.com.crescer.backend.consultation.dto.CreateConsultationRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consultas de um paciente (linha do tempo do prontuário). Conteúdo clínico: só o corpo clínico
 * (médico/admin) acessa; a secretaria não vê o prontuário. Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/consultations")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class ConsultationController {

  private final ConsultationService service;

  public ConsultationController(ConsultationService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<ConsultationResponse> create(
      @PathVariable UUID patientId, @Valid @RequestBody CreateConsultationRequest request) {
    ConsultationResponse created = service.create(patientId, request);
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/consultations/" + created.id()))
        .body(created);
  }

  @GetMapping
  public PagedResponse<ConsultationResponse> list(@PathVariable UUID patientId, Pageable pageable) {
    return service.list(patientId, pageable);
  }

  @GetMapping("/{consultationId}")
  public ConsultationResponse get(@PathVariable UUID patientId, @PathVariable UUID consultationId) {
    return service.get(patientId, consultationId);
  }
}
