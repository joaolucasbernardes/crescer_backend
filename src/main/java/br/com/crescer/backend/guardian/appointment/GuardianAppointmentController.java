package br.com.crescer.backend.guardian.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.security.CurrentActor;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Agenda da criança no app da família: só leitura, restrita ao responsável e à criança vinculada
 * (cada acesso passa pelo guard no serviço, antes de qualquer dado — P-06/IDOR).
 */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/appointments")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianAppointmentController {

  private final GuardianAppointmentService service;

  public GuardianAppointmentController(GuardianAppointmentService service) {
    this.service = service;
  }

  @GetMapping
  public List<AppointmentResponse> list(@PathVariable UUID patientId) {
    return service.list(currentAccountId(), patientId);
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
