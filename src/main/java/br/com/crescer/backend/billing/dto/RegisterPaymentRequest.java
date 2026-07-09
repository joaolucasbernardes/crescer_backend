package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.PaymentMethod;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Dados do recebimento. {@code paidAt} é opcional (o serviço usa o instante atual se ausente). O
 * pagador (nome/documento) fica em snapshot no recibo — a interface pré-preenche com o responsável.
 * {@code installments} vale só para cartão de crédito (1 = à vista, até 12x); ignorado nas demais.
 */
public record RegisterPaymentRequest(
    @NotNull PaymentMethod method,
    Instant paidAt,
    @Size(max = 160) String payerName,
    @Size(max = 20) String payerDocument,
    @Min(1) @Max(12) Integer installments) {}
