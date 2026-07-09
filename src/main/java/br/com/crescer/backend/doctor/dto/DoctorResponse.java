package br.com.crescer.backend.doctor.dto;

import java.util.UUID;

/** Médico da clínica para os seletores da equipe (cadastro de paciente, agenda). Só id e nome. */
public record DoctorResponse(UUID id, String name) {}
