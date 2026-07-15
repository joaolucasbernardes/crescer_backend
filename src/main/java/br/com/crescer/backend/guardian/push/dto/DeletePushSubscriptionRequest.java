package br.com.crescer.backend.guardian.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cancelamento de uma inscrição de push deste dispositivo. */
public record DeletePushSubscriptionRequest(@NotBlank @Size(max = 2048) String endpoint) {}
