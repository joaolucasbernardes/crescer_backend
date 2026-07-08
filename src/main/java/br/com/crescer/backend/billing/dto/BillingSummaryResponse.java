package br.com.crescer.backend.billing.dto;

import java.math.BigDecimal;
import java.time.Instant;

/** Números do painel do Financeiro numa janela: recebido, pendente, recebimentos e ticket médio. */
public record BillingSummaryResponse(
    Instant from,
    Instant to,
    BigDecimal received,
    BigDecimal pending,
    long receivedCount,
    BigDecimal averageTicket) {}
