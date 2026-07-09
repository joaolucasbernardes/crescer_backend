package br.com.crescer.backend.doctor.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Vincula um médico da clínica a um paciente. */
public record LinkDoctorRequest(@NotNull UUID doctorId) {}
