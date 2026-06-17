package br.com.crescer.backend.vaccine.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Registro de uma dose aplicada, com a rastreabilidade exigida (RN-10). */
public record RecordVaccineRequest(
    @NotBlank @Size(max = 40) String vaccineCode,
    @Positive int doseNumber,
    @NotNull @PastOrPresent LocalDate appliedOn,
    @Size(max = 60) String lot,
    @Size(max = 120) String manufacturer,
    @Size(max = 160) String applicator) {}
