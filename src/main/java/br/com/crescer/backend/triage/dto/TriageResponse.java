package br.com.crescer.backend.triage.dto;

import java.time.Instant;
import java.util.UUID;

/** Triagem pré-consulta como os dois lados a leem — sempre atribuída ao responsável (RN-15). */
public record TriageResponse(
    UUID id,
    UUID appointmentId,
    String mainComplaint,
    String symptoms,
    Integer startedDaysAgo,
    String medications,
    String questions,
    String guardianName,
    Instant updatedAt) {}
