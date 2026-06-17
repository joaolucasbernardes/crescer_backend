package br.com.crescer.backend.milestone;

import java.time.LocalDate;

/** Referência de um marco já atingido, para o cálculo de situação. */
public record AchievedMilestoneRef(String code, LocalDate achievedOn) {}
