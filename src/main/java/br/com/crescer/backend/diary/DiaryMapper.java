package br.com.crescer.backend.diary;

import br.com.crescer.backend.diary.dto.DailyRecordResponse;

/** Converte o registro do diário para o DTO da API (nunca a entidade crua). */
public final class DiaryMapper {

  private DiaryMapper() {}

  public static DailyRecordResponse toResponse(DailyRecord record) {
    return new DailyRecordResponse(
        record.getId(),
        record.getType(),
        record.getValue(),
        record.getNote(),
        record.getRecordedAt(),
        record.getGuardian().getFullName(),
        record.getReviewedAt(),
        record.getReviewedBy() == null ? null : record.getReviewedBy().getName(),
        record.getCreatedAt());
  }
}
