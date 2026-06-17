package br.com.crescer.backend.appointment.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Dados para agendar uma consulta. */
public record ScheduleAppointmentRequest(
    @NotNull @Future Instant scheduledAt, @Size(max = 300) String reason) {}
