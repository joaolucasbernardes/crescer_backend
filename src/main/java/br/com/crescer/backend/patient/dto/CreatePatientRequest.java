package br.com.crescer.backend.patient.dto;

import br.com.crescer.backend.patient.BiologicalSex;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Dados para cadastrar um paciente. O responsável é obrigatório: nenhuma criança é cadastrada sem
 * ao menos um responsável legal e seu consentimento (RN-14), criados na mesma transação.
 */
public record CreatePatientRequest(
    @NotBlank @Size(max = 160) String fullName,
    @NotNull @PastOrPresent LocalDate birthDate,
    @NotNull BiologicalSex sex,
    @NotNull @Valid PrimaryGuardianRequest guardian) {}
