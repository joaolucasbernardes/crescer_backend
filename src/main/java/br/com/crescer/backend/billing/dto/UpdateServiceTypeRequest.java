package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.ServiceTypeKind;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Dados para editar nome, descrição, preço e categoria de um tipo de atendimento. */
public record UpdateServiceTypeRequest(
    @NotBlank @Size(max = 120) String name,
    @Size(max = 300) String description,
    @NotNull @PositiveOrZero BigDecimal price,
    @NotNull ServiceTypeKind kind) {}
