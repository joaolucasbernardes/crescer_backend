package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.ServiceTypeKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Dados para criar um tipo de atendimento na tabela de preços. */
public record CreateServiceTypeRequest(
    @NotBlank @Size(max = 120) String name,
    @Size(max = 300) String description,
    @NotNull @PositiveOrZero BigDecimal price,
    @NotNull ServiceTypeKind kind) {}
