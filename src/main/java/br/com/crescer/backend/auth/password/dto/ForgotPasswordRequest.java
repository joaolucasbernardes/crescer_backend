package br.com.crescer.backend.auth.password.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Pedido de redefinição de senha por e-mail ("esqueci a senha"). */
public record ForgotPasswordRequest(@NotBlank @Email @Size(max = 255) String email) {}
