package br.com.crescer.backend.guardian.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.guardian.appointment.dto.GuardianRescheduleRequest;
import br.com.crescer.backend.security.CurrentActor;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Agenda da criança no app da família, restrita ao responsável e à criança vinculada (cada acesso
 * passa pelo guard no serviço, antes de qualquer dado — P-06/IDOR). Além da leitura, o responsável
 * confirma presença e pede remarcação — quem remarca de fato é a clínica.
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

  @PostMapping("/{appointmentId}/confirm")
  public AppointmentResponse confirm(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.confirm(currentAccountId(), patientId, appointmentId);
  }

  @PostMapping("/{appointmentId}/reschedule-request")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public void requestReschedule(
      @PathVariable UUID patientId,
      @PathVariable UUID appointmentId,
      @Valid @RequestBody GuardianRescheduleRequest request) {
    service.requestReschedule(currentAccountId(), patientId, appointmentId, request.note());
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
