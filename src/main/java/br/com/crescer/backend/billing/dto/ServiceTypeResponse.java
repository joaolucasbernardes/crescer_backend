package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.ServiceTypeKind;
import java.math.BigDecimal;
import java.util.UUID;

/** Item da tabela de preços exposto à interface. */
public record ServiceTypeResponse(
    UUID id,
    String name,
    String description,
    BigDecimal price,
    ServiceTypeKind kind,
    boolean active) {}
