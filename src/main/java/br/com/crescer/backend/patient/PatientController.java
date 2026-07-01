package br.com.crescer.backend.patient;

import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.patient.dto.ArchivePatientRequest;
import br.com.crescer.backend.patient.dto.CreatePatientRequest;
import br.com.crescer.backend.patient.dto.PatientResponse;
import br.com.crescer.backend.patient.dto.UpdatePatientRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CRUD de pacientes. Acesso restrito à equipe da clínica (RN-18); o isolamento por clínica é
 * garantido na camada de dados (P-06), não confiando em id vindo do cliente.
 */
@RestController
@RequestMapping("/api/v1/patients")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class PatientController {

  private final PatientService service;

  public PatientController(PatientService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<PatientResponse> create(@Valid @RequestBody CreatePatientRequest request) {
    PatientResponse created = service.create(request);
    return ResponseEntity.created(URI.create("/api/v1/patients/" + created.id())).body(created);
  }

  @GetMapping("/{id}")
  public PatientResponse get(@PathVariable UUID id) {
    return service.get(id);
  }

  @GetMapping
  public PagedResponse<PatientResponse> list(Pageable pageable) {
    return service.list(pageable);
  }

  @PutMapping("/{id}")
  public PatientResponse update(
      @PathVariable UUID id, @Valid @RequestBody UpdatePatientRequest request) {
    return service.update(id, request);
  }

  /** Pacientes arquivados — visão administrativa (ADMIN). */
  @GetMapping("/archived")
  @PreAuthorize("hasRole('ADMIN')")
  public PagedResponse<PatientResponse> listArchived(Pageable pageable) {
    return service.listArchived(pageable);
  }

  /**
   * Arquiva o paciente (poder do ADMIN). Não é exclusão física: o prontuário é preservado por
   * obrigação legal de guarda; o paciente apenas sai da operação e pode ser restaurado.
   */
  @PostMapping("/{id}/archive")
  @PreAuthorize("hasRole('ADMIN')")
  public PatientResponse archive(
      @PathVariable UUID id, @Valid @RequestBody(required = false) ArchivePatientRequest request) {
    return service.archive(id, request == null ? null : request.reason());
  }

  /** Restaura um paciente arquivado (ADMIN). */
  @PostMapping("/{id}/restore")
  @PreAuthorize("hasRole('ADMIN')")
  public PatientResponse restore(@PathVariable UUID id) {
    return service.restore(id);
  }
}
