package br.com.crescer.backend.evolution.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Conteúdo de um adendo a uma evolução já assinada. */
public record AddendumRequest(@NotBlank @Size(max = 20_000) String content) {}
