package br.com.crescer.backend.milestone.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Registro de um marco atingido pela criança. */
public record RecordMilestoneRequest(
    @NotBlank @Size(max = 40) String milestoneCode, @NotNull @PastOrPresent LocalDate achievedOn) {}
