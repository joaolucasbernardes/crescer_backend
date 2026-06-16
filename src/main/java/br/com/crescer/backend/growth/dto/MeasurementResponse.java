package br.com.crescer.backend.growth.dto;

import br.com.crescer.backend.growth.MeasurementOrigin;
import br.com.crescer.backend.growth.MeasurementType;
import br.com.crescer.backend.growth.lms.GrowthClassification;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Medida com o resultado do cálculo na curva (z-score/percentil/classificação podem ser nulos). */
public record MeasurementResponse(
    UUID id,
    MeasurementType type,
    BigDecimal value,
    LocalDate measuredOn,
    int ageDays,
    Double zScore,
    Double percentile,
    GrowthClassification classification,
    MeasurementOrigin origin,
    Instant createdAt) {}
