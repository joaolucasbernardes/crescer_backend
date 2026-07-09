package br.com.crescer.backend.patient.dto;

import br.com.crescer.backend.patient.BiologicalSex;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Dados para cadastrar um paciente. O responsável é obrigatório (RN-14) e ao menos um médico
 * responsável também: quem cria escolhe de quem a criança é paciente. Tudo na mesma transação.
 */
public record CreatePatientRequest(
    @NotBlank @Size(max = 160) String fullName,
    @NotNull @PastOrPresent LocalDate birthDate,
    @NotNull BiologicalSex sex,
    @NotEmpty List<UUID> doctorIds,
    @NotNull @Valid PrimaryGuardianRequest guardian) {}
