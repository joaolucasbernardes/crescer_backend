package br.com.crescer.backend.message.dto;

import java.time.Instant;
import java.util.UUID;

/** Mensagem do prontuário. */
public record MessageResponse(UUID id, String content, UUID authorId, Instant createdAt) {}
