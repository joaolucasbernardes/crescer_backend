package br.com.crescer.backend.guardian;

import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.guardian.dto.CreateGuardianRequest;
import br.com.crescer.backend.guardian.dto.GuardianResponse;
import br.com.crescer.backend.guardian.dto.UpdateGuardianRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CRUD de responsáveis. Acesso restrito à equipe da clínica (RN-18); isolamento por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/guardians")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class GuardianController {

  private final GuardianService service;

  public GuardianController(GuardianService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<GuardianResponse> create(
      @Valid @RequestBody CreateGuardianRequest request) {
    GuardianResponse created = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/guardians/" + created.id())).body(created);
  }

  @GetMapping("/{id}")
  public GuardianResponse get(@PathVariable UUID id) {
    return service.get(id);
  }

  @GetMapping
  public PagedResponse<GuardianResponse> list(Pageable pageable) {
    return service.list(pageable);
  }

  @PutMapping("/{id}")
  public GuardianResponse update(
      @PathVariable UUID id, @Valid @RequestBody UpdateGuardianRequest request) {
    return service.update(id, request);
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable UUID id) {
    service.delete(id);
    return ResponseEntity.noContent().build();
  }
}
