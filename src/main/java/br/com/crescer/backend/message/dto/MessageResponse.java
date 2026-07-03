package br.com.crescer.backend.message.dto;

import br.com.crescer.backend.message.SenderKind;
import java.time.Instant;
import java.util.UUID;

/**
 * Mensagem do prontuário. {@code senderKind} diz de que lado veio (equipe ou responsável) para a UI
 * posicionar o balão e rotular o autor; os recibos de leitura ficam nulos enquanto o outro lado não
 * abriu a conversa. Quando {@code hasImage}, o cliente busca o binário pelo endpoint de imagem da
 * própria mensagem ({@code content} pode ser nulo — imagem sem legenda).
 */
public record MessageResponse(
    UUID id,
    String content,
    SenderKind senderKind,
    UUID authorId,
    String authorName,
    boolean hasImage,
    String imageContentType,
    Long imageSizeBytes,
    UUID telemedicineSessionId,
    Instant createdAt,
    Instant readByClinicAt,
    Instant readByGuardianAt) {}
