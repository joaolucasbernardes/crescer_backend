package br.com.crescer.backend.consultation.dto;

import br.com.crescer.backend.consultation.ConsultationType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Dados para registrar uma consulta. O motivo (queixa) é opcional, típico de consulta aguda. */
public record CreateConsultationRequest(
    @NotNull ConsultationType type,
    @NotNull Instant occurredAt,
    @Size(max = 500) String chiefComplaint) {}
