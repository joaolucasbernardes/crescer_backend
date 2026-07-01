package br.com.crescer.backend.appointment.dto;

import br.com.crescer.backend.appointment.AppointmentStatus;
import java.time.Instant;
import java.util.UUID;

/** Agendamento. Inclui o nome do paciente para a agenda exibir de quem é a consulta. */
public record AppointmentResponse(
    UUID id,
    UUID patientId,
    String patientName,
    Instant scheduledAt,
    String reason,
    AppointmentStatus status,
    Instant createdAt) {}
