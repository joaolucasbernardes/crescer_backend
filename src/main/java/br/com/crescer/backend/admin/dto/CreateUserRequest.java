package br.com.crescer.backend.admin.dto;

import br.com.crescer.backend.user.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;

/**
 * Criação de usuário pelo admin. A senha é definida agora; o MFA é configurado no primeiro acesso.
 */
public record CreateUserRequest(
    @NotBlank @Size(max = 160) String name,
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(min = 8, max = 72) String password,
    @NotEmpty Set<Role> roles) {}
