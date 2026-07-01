package br.com.crescer.backend.vaccine.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados para corrigir uma vacina do catálogo. */
public record UpdateVaccineCatalogRequest(
    @NotBlank @Size(max = 40) String code,
    @NotBlank @Size(max = 120) String name,
    @Size(max = 120) String manufacturer) {}
