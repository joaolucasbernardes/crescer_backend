package br.com.crescer.backend.patient.dto;

import br.com.crescer.backend.patient.BiologicalSex;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Dados para corrigir o cadastro de um paciente. */
public record UpdatePatientRequest(
    @NotBlank @Size(max = 160) String fullName,
    @NotNull @PastOrPresent LocalDate birthDate,
    @NotNull BiologicalSex sex) {}
