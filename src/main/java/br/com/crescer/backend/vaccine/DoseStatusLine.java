package br.com.crescer.backend.vaccine;

import java.time.LocalDate;

/** Uma linha do painel de situação vacinal: a dose prevista e seu estado para a criança. */
public record DoseStatusLine(
    String vaccineCode,
    String vaccineName,
    int doseNumber,
    LocalDate dueDate,
    DoseStatus status,
    LocalDate appliedOn) {}
