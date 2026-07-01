package br.com.crescer.backend.audit;

import br.com.crescer.backend.audit.dto.AuditEntryResponse;
import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Consulta da trilha de auditoria pela administração (ADMIN). Somente leitura — o log é imutável
 * (P-03, A08) — e escopado pela clínica do tenant: um admin vê apenas os eventos da própria
 * clínica.
 */
@RestController
@RequestMapping("/api/v1/admin/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

  private final AuditLogRepository repository;

  public AuditController(AuditLogRepository repository) {
    this.repository = repository;
  }

  @GetMapping
  public PagedResponse<AuditEntryResponse> list(Pageable pageable) {
    return PagedResponse.from(
        repository.findByClinicIdOrderBySeqDesc(currentClinicId(), pageable),
        AuditEntryResponse::from);
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
