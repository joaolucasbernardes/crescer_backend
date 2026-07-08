package br.com.crescer.backend.billing.dto;

import br.com.crescer.backend.billing.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/**
 * Dados do recebimento. {@code paidAt} é opcional (o serviço usa o instante atual se ausente). O
 * pagador (nome/documento) fica em snapshot no recibo — a interface pré-preenche com o responsável.
 */
public record RegisterPaymentRequest(
    @NotNull PaymentMethod method,
    Instant paidAt,
    @Size(max = 160) String payerName,
    @Size(max = 20) String payerDocument) {}
