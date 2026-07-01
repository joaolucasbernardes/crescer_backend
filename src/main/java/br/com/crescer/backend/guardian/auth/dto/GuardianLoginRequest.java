package br.com.crescer.backend.guardian.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Credenciais de login do responsável. Sem TOTP: não é perfil clínico (RN-19 não se aplica). */
public record GuardianLoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
