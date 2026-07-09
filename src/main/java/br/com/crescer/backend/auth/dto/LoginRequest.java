package br.com.crescer.backend.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Credenciais de login. {@code code} é o TOTP, exigido de todo usuário interno (RN-19). */
public record LoginRequest(
    @Email @NotBlank String email,
    @NotBlank String password,
    @Pattern(regexp = "\\d{6}", message = "O código de verificação deve ter 6 dígitos")
        String code) {}
