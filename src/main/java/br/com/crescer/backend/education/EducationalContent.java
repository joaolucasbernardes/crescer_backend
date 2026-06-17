package br.com.crescer.backend.education;

/**
 * Conteúdo educativo voltado à idade da criança (RN da Fase 4): aplicável quando a idade está entre
 * {@code minAgeDays} e {@code maxAgeDays}. É material editorial, não dado clínico do paciente.
 */
public record EducationalContent(
    String code, String title, String body, int minAgeDays, int maxAgeDays) {}
