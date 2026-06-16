package br.com.crescer.backend.growth.dto;

import br.com.crescer.backend.growth.MeasurementOrigin;
import br.com.crescer.backend.growth.MeasurementType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Dados para registrar uma medida. A origem é opcional (padrão: medida no consultório). */
public record CreateMeasurementRequest(
    @NotNull MeasurementType type,
    @NotNull @Positive BigDecimal value,
    @NotNull @PastOrPresent LocalDate measuredOn,
    MeasurementOrigin origin) {}
