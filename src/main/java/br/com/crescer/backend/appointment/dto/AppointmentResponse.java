package br.com.crescer.backend.appointment.dto;

import br.com.crescer.backend.appointment.AppointmentStatus;
import java.time.Instant;
import java.util.UUID;

/** Agendamento. */
public record AppointmentResponse(
    UUID id,
    UUID patientId,
    Instant scheduledAt,
    String reason,
    AppointmentStatus status,
    Instant createdAt) {}
