package br.com.crescer.backend.patient.dto;

import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.guardian.dto.AddressRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Responsável legal informado no cadastro do paciente. Toda criança nasce vinculada a um
 * responsável com consentimento registrado (RN-14) — por isso o bloco é obrigatório. O telefone é
 * exigido para que a clínica consiga contatar a família; demais dados de contato e o endereço são
 * opcionais.
 */
public record PrimaryGuardianRequest(
    @NotBlank @Size(max = 160) String fullName,
    @Pattern(regexp = "\\d{11}", message = "O CPF deve ter 11 dígitos") String cpf,
    @Email @Size(max = 255) String email,
    @NotBlank @Size(max = 20) String phone,
    @Valid AddressRequest address,
    @NotNull Relationship relationship,
    @NotBlank @Size(max = 40) String consentTermVersion) {}
