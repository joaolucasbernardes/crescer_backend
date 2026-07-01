package br.com.crescer.backend.guardian.dto;

import java.time.Instant;
import java.util.UUID;

/** Representação de um responsável para a API. */
public record GuardianResponse(
    UUID id,
    String fullName,
    String cpf,
    String email,
    String phone,
    AddressResponse address,
    Instant createdAt,
    Instant updatedAt) {}
