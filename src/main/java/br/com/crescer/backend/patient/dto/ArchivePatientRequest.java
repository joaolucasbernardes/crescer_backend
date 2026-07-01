package br.com.crescer.backend.patient.dto;

import jakarta.validation.constraints.Size;

/** Motivo (opcional) do arquivamento, registrado junto ao paciente para fins de auditoria. */
public record ArchivePatientRequest(@Size(max = 500) String reason) {}
