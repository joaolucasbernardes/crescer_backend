package br.com.crescer.backend.message;

import br.com.crescer.backend.message.dto.MessageResponse;

/**
 * Converte a mensagem em resposta, resolvendo o autor conforme a origem (equipe ou responsável).
 * Estático e compartilhado pelos dois lados (médico e app da família) para não duplicar a regra.
 */
public final class MessageMapper {

  private MessageMapper() {}

  public static MessageResponse toResponse(Message message) {
    boolean fromGuardian = message.getSenderKind() == SenderKind.GUARDIAN;
    var authorId = fromGuardian ? message.getGuardianAuthor().getId() : message.getAuthor().getId();
    var authorName =
        fromGuardian ? message.getGuardianAuthor().getFullName() : message.getAuthor().getName();
    return new MessageResponse(
        message.getId(),
        message.getContent(),
        message.getSenderKind(),
        authorId,
        authorName,
        message.hasImage(),
        message.getImageContentType(),
        message.getImageSizeBytes(),
        message.getCreatedAt(),
        message.getReadByClinicAt(),
        message.getReadByGuardianAt());
  }
}
