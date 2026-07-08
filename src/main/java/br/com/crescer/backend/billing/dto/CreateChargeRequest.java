package br.com.crescer.backend.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * Lançamento manual de uma cobrança (encaixe sem agenda). O {@code serviceTypeId} é opcional e só
 * referencia o tipo — descrição e valor já vêm resolvidos (a interface preenche a partir da tabela
 * de preços).
 */
public record CreateChargeRequest(
    @NotNull UUID patientId,
    UUID serviceTypeId,
    @NotBlank @Size(max = 200) String description,
    @NotNull @PositiveOrZero BigDecimal amount,
    @Size(max = 300) String notes) {}
