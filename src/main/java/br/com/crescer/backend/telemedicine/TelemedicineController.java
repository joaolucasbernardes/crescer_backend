package br.com.crescer.backend.telemedicine;

import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.telemedicine.dto.TelemedicineJoinResponse;
import br.com.crescer.backend.telemedicine.dto.TelemedicineSessionResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Teleconsulta pelo lado do médico: iniciar a sala (abre para o responsável), encerrar e consultar
 * a situação. Restrito a perfis clínicos; a checagem de anfitrião (médico responsável/ADMIN) e o
 * isolamento por clínica ficam no serviço (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/appointments/{appointmentId}/telemedicine")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class TelemedicineController {

  private final TelemedicineService service;

  public TelemedicineController(TelemedicineService service) {
    this.service = service;
  }

  @GetMapping
  public TelemedicineSessionResponse status(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.status(patientId, appointmentId);
  }

  @PostMapping("/join")
  public TelemedicineJoinResponse join(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.doctorJoin(patientId, appointmentId, currentActorId());
  }

  @PostMapping("/end")
  public TelemedicineSessionResponse end(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.end(patientId, appointmentId, currentActorId());
  }

  private static UUID currentActorId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
