package br.com.crescer.backend.guardian.diary.dto;

import br.com.crescer.backend.diary.DailyRecordType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Registro do diário enviado pelo app da família. O valor numérico é validado por tipo no serviço
 * (peso em kg, temperatura em °C, sono em horas); nota livre curta.
 */
public record CreateDailyRecordRequest(
    @NotNull DailyRecordType type,
    BigDecimal value,
    @Size(max = 500) String note,
    @NotNull @PastOrPresent Instant recordedAt) {}
