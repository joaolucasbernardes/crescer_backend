package br.com.crescer.backend.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Agenda da clínica: todos os agendamentos numa janela de tempo. Isolado por clínica (P-06) — só
 * aparecem os agendamentos da clínica do usuário autenticado.
 */
@RestController
@RequestMapping("/api/v1/agenda")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class AgendaController {

  private final AppointmentService service;

  public AgendaController(AppointmentService service) {
    this.service = service;
  }

  @GetMapping
  public List<AppointmentResponse> agenda(
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
    return service.agenda(from, to);
  }
}
