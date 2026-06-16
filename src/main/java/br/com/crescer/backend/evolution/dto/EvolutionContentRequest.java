package br.com.crescer.backend.evolution.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Conteúdo de uma evolução (criar rascunho ou editar enquanto não assinada). */
public record EvolutionContentRequest(@NotBlank @Size(max = 20_000) String content) {}
