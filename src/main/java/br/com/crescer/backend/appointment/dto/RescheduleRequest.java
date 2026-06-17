package br.com.crescer.backend.appointment.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** Novo horário para remarcar um agendamento. */
public record RescheduleRequest(@NotNull @Future Instant scheduledAt) {}
