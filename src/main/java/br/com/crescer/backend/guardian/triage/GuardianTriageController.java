package br.com.crescer.backend.guardian.triage;

import br.com.crescer.backend.guardian.triage.dto.SaveTriageRequest;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.triage.dto.TriageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Preparo da consulta no app da família (RN-15). PUT porque salvar de novo revisa o mesmo preparo
 * (um por agendamento). O GET devolve 204 quando ainda não há preparo — não é erro, é convite.
 */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/appointments/{appointmentId}/triage")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianTriageController {

  private final GuardianTriageService service;

  public GuardianTriageController(GuardianTriageService service) {
    this.service = service;
  }

  @GetMapping
  public ResponseEntity<TriageResponse> get(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service
        .find(currentAccountId(), patientId, appointmentId)
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  @PutMapping
  public TriageResponse save(
      @PathVariable UUID patientId,
      @PathVariable UUID appointmentId,
      @Valid @RequestBody SaveTriageRequest request) {
    return service.save(currentAccountId(), patientId, appointmentId, request);
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
