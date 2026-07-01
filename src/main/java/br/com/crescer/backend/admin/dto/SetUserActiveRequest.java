package br.com.crescer.backend.admin.dto;

import jakarta.validation.constraints.NotNull;

/** Ativa ou desativa um usuário. Usuário inativo não autentica (bloqueado no login). */
public record SetUserActiveRequest(@NotNull Boolean active) {}
