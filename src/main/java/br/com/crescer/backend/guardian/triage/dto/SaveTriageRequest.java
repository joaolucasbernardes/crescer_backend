package br.com.crescer.backend.guardian.triage.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Preparo da consulta enviado pelo responsável: motivo obrigatório, o resto ajuda o médico. */
public record SaveTriageRequest(
    @NotBlank @Size(max = 300) String mainComplaint,
    @Size(max = 500) String symptoms,
    @Min(0) @Max(365) Integer startedDaysAgo,
    @Size(max = 300) String medications,
    @Size(max = 500) String questions) {}
