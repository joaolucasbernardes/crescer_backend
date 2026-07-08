package br.com.crescer.backend.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.appointment.dto.RescheduleRequest;
import br.com.crescer.backend.appointment.dto.ScheduleAppointmentRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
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
 * Agendamentos de um paciente: marcar, listar, confirmar, remarcar, cancelar e concluir. Aninhado
 * sob o paciente; restrito à equipe da clínica (RN-18) e isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/appointments")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class AppointmentController {

  private final AppointmentService service;

  public AppointmentController(AppointmentService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<AppointmentResponse> schedule(
      @PathVariable UUID patientId, @Valid @RequestBody ScheduleAppointmentRequest request) {
    AppointmentResponse created =
        service.schedule(
            patientId,
            request.scheduledAt(),
            request.reason(),
            request.modality(),
            request.professionalId(),
            request.serviceTypeId());
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/appointments/" + created.id()))
        .body(created);
  }

  @GetMapping
  public List<AppointmentResponse> list(@PathVariable UUID patientId) {
    return service.listByPatient(patientId);
  }

  @PostMapping("/{appointmentId}/confirm")
  public AppointmentResponse confirm(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.confirm(patientId, appointmentId);
  }

  @PostMapping("/{appointmentId}/cancel")
  public AppointmentResponse cancel(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.cancel(patientId, appointmentId);
  }

  @PostMapping("/{appointmentId}/complete")
  public AppointmentResponse complete(
      @PathVariable UUID patientId, @PathVariable UUID appointmentId) {
    return service.complete(patientId, appointmentId);
  }

  @PutMapping("/{appointmentId}/reschedule")
  public AppointmentResponse reschedule(
      @PathVariable UUID patientId,
      @PathVariable UUID appointmentId,
      @Valid @RequestBody RescheduleRequest request) {
    return service.reschedule(patientId, appointmentId, request.scheduledAt());
  }
}
