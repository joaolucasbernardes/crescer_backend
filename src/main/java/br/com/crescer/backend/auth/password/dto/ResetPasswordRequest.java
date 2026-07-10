package br.com.crescer.backend.auth.password.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Conclusão da redefinição: o token recebido por e-mail e a nova senha. */
public record ResetPasswordRequest(
    @NotBlank String token, @NotBlank @Size(min = 8, max = 72) String newPassword) {}
