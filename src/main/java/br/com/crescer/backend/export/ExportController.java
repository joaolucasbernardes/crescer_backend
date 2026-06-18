package br.com.crescer.backend.export;

import br.com.crescer.backend.export.dto.PatientExport;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exportação dos dados de um paciente (RN-17 / LGPD): entrega o prontuário completo como um JSON
 * baixável, a pedido do responsável. Restrito à clínica responsável e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/export")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class ExportController {

  private final ExportService service;

  public ExportController(ExportService service) {
    this.service = service;
  }

  @GetMapping
  public ResponseEntity<PatientExport> export(@PathVariable UUID patientId) {
    PatientExport export = service.export(patientId);
    ContentDisposition disposition =
        ContentDisposition.attachment().filename("paciente-" + patientId + ".json").build();
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .contentType(MediaType.APPLICATION_JSON)
        .body(export);
  }
}
