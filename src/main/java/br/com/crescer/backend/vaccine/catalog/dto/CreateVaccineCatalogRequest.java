package br.com.crescer.backend.vaccine.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados para cadastrar uma vacina no catálogo da clínica. */
public record CreateVaccineCatalogRequest(
    @NotBlank @Size(max = 40) String code,
    @NotBlank @Size(max = 120) String name,
    @Size(max = 120) String manufacturer) {}
