package br.com.crescer.backend.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Conteúdo de uma mensagem. */
public record CreateMessageRequest(@NotBlank @Size(max = 5_000) String content) {}
