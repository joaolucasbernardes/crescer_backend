package br.com.crescer.backend.diary.dto;

import br.com.crescer.backend.diary.DailyRecordType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Registro do diário como os dois lados o leem. A origem é sempre exibida: dado informado pelo
 * responsável só vira dado clínico validado quando o médico revisa (RN-15).
 */
public record DailyRecordResponse(
    UUID id,
    DailyRecordType type,
    BigDecimal value,
    String note,
    Instant recordedAt,
    String guardianName,
    Instant reviewedAt,
    String reviewedByName,
    Instant createdAt) {}
