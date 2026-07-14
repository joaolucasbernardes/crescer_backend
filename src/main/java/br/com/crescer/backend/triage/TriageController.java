package br.com.crescer.backend.triage;

import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.triage.dto.TriageResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Leitura da triagem pré-consulta pelo consultório: o que a família preparou chega ao médico antes
 * do atendimento (RN-15). Conteúdo clínico — fora do alcance da secretária (RN-18).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/appointments/{appointmentId}/triage")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class TriageController {

  private final AppointmentTriageRepository triages;
  private final PatientAccessService patientAccess;

  public TriageController(AppointmentTriageRepository triages, PatientAccessService patientAccess) {
    this.triages = triages;
    this.patientAccess = patientAccess;
  }

  @GetMapping
  @Transactional(readOnly = true)
  public TriageResponse get(@PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    patientAccess.requireAccessible(patientId);
    return triages
        .findScoped(patientId, appointmentId)
        .map(TriageMapper::toResponse)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Esta consulta não tem preparo da família."));
  }
}
