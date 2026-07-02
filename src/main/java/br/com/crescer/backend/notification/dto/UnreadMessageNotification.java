package br.com.crescer.backend.notification.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Aviso de mensagem do responsável ainda não lida pela equipe. Traz o mínimo para o balão do
 * painel: de quem é, em qual prontuário e um trecho do texto. O {@code snippet} já vem truncado do
 * banco.
 */
public record UnreadMessageNotification(
    UUID messageId,
    UUID patientId,
    String patientName,
    String authorName,
    String snippet,
    Instant createdAt) {}
