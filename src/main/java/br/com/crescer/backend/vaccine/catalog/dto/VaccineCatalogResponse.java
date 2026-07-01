package br.com.crescer.backend.vaccine.catalog.dto;

import java.time.Instant;
import java.util.UUID;

/** Vacina do catálogo da clínica. */
public record VaccineCatalogResponse(
    UUID id, String code, String name, String manufacturer, Instant createdAt, Instant updatedAt) {}
