package br.com.crescer.backend.doctor.dto;

import java.time.Instant;
import java.util.UUID;

/** Médico vinculado a um paciente, para o painel de médicos do prontuário. */
public record PatientDoctorResponse(UUID doctorId, String doctorName, Instant assignedAt) {}
