package br.com.crescer.backend.evolution.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Evolução com seu estado de assinatura e os adendos associados. */
public record EvolutionResponse(
    UUID id,
    String content,
    boolean signed,
    UUID signedById,
    Instant signedAt,
    Instant createdAt,
    List<AddendumResponse> addenda) {}
