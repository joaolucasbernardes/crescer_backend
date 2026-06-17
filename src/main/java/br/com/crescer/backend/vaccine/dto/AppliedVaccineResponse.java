package br.com.crescer.backend.vaccine.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Dose aplicada registrada. */
public record AppliedVaccineResponse(
    UUID id,
    String vaccineCode,
    int doseNumber,
    LocalDate appliedOn,
    String lot,
    String manufacturer,
    String applicator,
    Instant createdAt) {}
