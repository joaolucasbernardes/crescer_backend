package br.com.crescer.backend.audit.dto;

import br.com.crescer.backend.audit.AuditLog;
import java.time.Instant;
import java.util.UUID;

/**
 * Entrada da trilha de auditoria exposta ao painel administrativo. Inclui {@code seq} (ordem da
 * cadeia) para evidenciar a sequência; não expõe os hashes internos.
 */
public record AuditEntryResponse(
    UUID id,
    long seq,
    Instant occurredAt,
    String actorEmail,
    String action,
    String httpMethod,
    String path,
    Integer statusCode,
    String ip) {

  public static AuditEntryResponse from(AuditLog log) {
    return new AuditEntryResponse(
        log.getId(),
        log.getSeq(),
        log.getOccurredAt(),
        log.getActorEmail(),
        log.getAction(),
        log.getHttpMethod(),
        log.getPath(),
        log.getStatusCode(),
        log.getIp());
  }
}
