package br.com.crescer.backend.patient.dto;

import br.com.crescer.backend.patient.BiologicalSex;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Representação de um paciente para a API. Nunca expõe a entidade JPA crua (claude.md §5). */
public record PatientResponse(
    UUID id,
    String fullName,
    LocalDate birthDate,
    BiologicalSex sex,
    boolean archived,
    Instant archivedAt,
    String archivedReason,
    Instant createdAt,
    Instant updatedAt) {}
