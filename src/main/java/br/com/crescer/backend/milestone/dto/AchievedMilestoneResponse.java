package br.com.crescer.backend.milestone.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Marco atingido registrado. */
public record AchievedMilestoneResponse(
    UUID id, String milestoneCode, LocalDate achievedOn, Instant createdAt) {}
