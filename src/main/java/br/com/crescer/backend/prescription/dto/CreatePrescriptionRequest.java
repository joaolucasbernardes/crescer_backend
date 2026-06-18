package br.com.crescer.backend.prescription.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Dados para emitir uma prescrição: observações gerais e ao menos um item. */
public record CreatePrescriptionRequest(
    @Size(max = 2_000) String notes, @NotEmpty @Valid List<CreatePrescriptionItemRequest> items) {}
