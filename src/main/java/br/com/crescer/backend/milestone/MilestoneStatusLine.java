package br.com.crescer.backend.milestone;

import java.time.LocalDate;

/** Linha do painel de marcos: o marco previsto e seu estado para a criança. */
public record MilestoneStatusLine(
    String code,
    MilestoneDomain domain,
    String description,
    int limitAgeDays,
    MilestoneStatus status,
    LocalDate achievedOn) {}
