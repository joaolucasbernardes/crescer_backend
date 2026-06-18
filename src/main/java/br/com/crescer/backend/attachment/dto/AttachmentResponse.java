package br.com.crescer.backend.attachment.dto;

import java.time.Instant;
import java.util.UUID;

/** Metadados de um anexo para a API (o conteúdo é baixado por endpoint dedicado). */
public record AttachmentResponse(
    UUID id,
    String fileName,
    String contentType,
    long sizeBytes,
    UUID uploadedById,
    Instant createdAt) {}
