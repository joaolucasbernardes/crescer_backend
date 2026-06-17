package br.com.crescer.backend.allergy.dto;

import br.com.crescer.backend.allergy.AllergySeverity;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Alergia registrada de um paciente. */
public record AllergyResponse(
    UUID id,
    String substance,
    String reaction,
    AllergySeverity severity,
    LocalDate recordedOn,
    Instant createdAt) {}
