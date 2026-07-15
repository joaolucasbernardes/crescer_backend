package br.com.crescer.backend.guardian.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Inscrição de push gerada pelo navegador do responsável (endpoint + chaves de cifra). */
public record SavePushSubscriptionRequest(
    @NotBlank @Size(max = 2048) String endpoint,
    @NotBlank @Size(max = 128) String p256dh,
    @NotBlank @Size(max = 64) String auth) {}
