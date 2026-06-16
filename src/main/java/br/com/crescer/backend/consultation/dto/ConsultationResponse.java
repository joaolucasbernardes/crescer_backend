package br.com.crescer.backend.consultation.dto;

import br.com.crescer.backend.consultation.ConsultationType;
import java.time.Instant;
import java.util.UUID;

/** Representação de uma consulta para a API. */
public record ConsultationResponse(
    UUID id, ConsultationType type, Instant occurredAt, String chiefComplaint, Instant createdAt) {}
