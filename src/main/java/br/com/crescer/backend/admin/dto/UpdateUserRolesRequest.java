package br.com.crescer.backend.admin.dto;

import br.com.crescer.backend.user.Role;
import jakarta.validation.constraints.NotEmpty;
import java.util.Set;

/** Atualização dos papéis de um usuário (acesso por perfil, RN-18). */
public record UpdateUserRolesRequest(@NotEmpty Set<Role> roles) {}
