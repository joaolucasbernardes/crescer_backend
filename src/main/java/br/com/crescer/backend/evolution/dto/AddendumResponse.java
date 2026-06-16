package br.com.crescer.backend.evolution.dto;

import java.time.Instant;
import java.util.UUID;

/** Adendo de uma evolução. */
public record AddendumResponse(UUID id, String content, UUID authoredById, Instant createdAt) {}
