package br.com.crescer.backend.admin.dto;

import br.com.crescer.backend.user.Role;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Usuário visto pelo painel administrativo. Nunca expõe hash de senha nem segredo de MFA. */
public record AdminUserResponse(
    UUID id,
    String name,
    String email,
    Set<Role> roles,
    boolean active,
    boolean mfaEnabled,
    Instant createdAt) {}
