package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.CreateServiceTypeRequest;
import br.com.crescer.backend.billing.dto.ServiceTypeResponse;
import br.com.crescer.backend.billing.dto.UpdateServiceTypeRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tabela de preços da clínica. A equipe clínica lê (o agendamento precisa dos tipos ativos); só o
 * ADMIN cria/edita/ativa, pois é configuração da clínica (RN-18). Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/billing/service-types")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class ServiceTypeController {

  private final ServiceTypeService service;

  public ServiceTypeController(ServiceTypeService service) {
    this.service = service;
  }

  @GetMapping
  public List<ServiceTypeResponse> list(
      @RequestParam(name = "includeInactive", defaultValue = "false") boolean includeInactive) {
    return service.list(includeInactive);
  }

  @PostMapping
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ServiceTypeResponse> create(
      @Valid @RequestBody CreateServiceTypeRequest request) {
    ServiceTypeResponse created = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/billing/service-types/" + created.id()))
        .body(created);
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ServiceTypeResponse update(
      @PathVariable UUID id, @Valid @RequestBody UpdateServiceTypeRequest request) {
    return service.update(id, request);
  }

  @PatchMapping("/{id}/active")
  @PreAuthorize("hasRole('ADMIN')")
  public ServiceTypeResponse setActive(
      @PathVariable UUID id, @RequestParam("active") boolean active) {
    return service.setActive(id, active);
  }
}
