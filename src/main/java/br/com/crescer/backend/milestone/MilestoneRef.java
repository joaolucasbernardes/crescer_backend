package br.com.crescer.backend.milestone;

/**
 * Marco previsto no catálogo de referência: código, domínio, descrição e a idade-limite (em dias)
 * até a qual normalmente é atingido — passar dessa idade sem atingir é sinal de atenção (não
 * diagnóstico).
 */
public record MilestoneRef(
    String code, MilestoneDomain domain, String description, int limitAgeDays) {}
