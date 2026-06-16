package br.com.crescer.backend.audit;

import java.time.Instant;
import java.util.UUID;

/**
 * Dados de um evento a registrar na auditoria. Ator e clínica podem ser nulos (ex.: tentativa de
 * login antes de autenticar).
 */
public record AuditEntry(
    Instant occurredAt,
    UUID actorUserId,
    String actorEmail,
    UUID clinicId,
    String action,
    String httpMethod,
    String path,
    Integer statusCode,
    String ip) {}
