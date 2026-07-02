package br.com.crescer.backend.guardian.telemedicine;

import br.com.crescer.backend.guardian.telemedicine.dto.GuardianJoinRequest;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.telemedicine.dto.TelemedicineJoinResponse;
import br.com.crescer.backend.telemedicine.dto.TelemedicineSessionResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Teleconsulta pelo app da família: a tela de espera consulta a situação em polling e só entra
 * quando o médico abre a sala. Restrito ao responsável e à criança vinculada (P-06/IDOR), garantido
 * no serviço antes de qualquer dado.
 */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/appointments/{appointmentId}/telemedicine")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianTelemedicineController {

  private final GuardianTelemedicineService service;

  public GuardianTelemedicineController(GuardianTelemedicineService service) {
    this.service = service;
  }

  @GetMapping
  public TelemedicineSessionResponse status(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.status(currentAccountId(), patientId, appointmentId);
  }

  @PostMapping("/join")
  public TelemedicineJoinResponse join(
      @PathVariable UUID patientId,
      @PathVariable UUID appointmentId,
      @Valid @RequestBody GuardianJoinRequest request) {
    return service.join(currentAccountId(), patientId, appointmentId, request.consentTermVersion());
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
