package br.com.crescer.backend.guardian.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Dados para cadastrar um responsável. Contato, CPF e endereço são opcionais (minimização, LGPD).
 */
public record CreateGuardianRequest(
    @NotBlank @Size(max = 160) String fullName,
    @Pattern(regexp = "\\d{11}", message = "O CPF deve ter 11 dígitos") String cpf,
    @Email @Size(max = 255) String email,
    @Size(max = 20) String phone,
    @Valid AddressRequest address) {}
