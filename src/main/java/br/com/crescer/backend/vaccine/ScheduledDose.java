package br.com.crescer.backend.vaccine;

/** Dose prevista no calendário de referência: vacina, número da dose e idade recomendada (dias). */
public record ScheduledDose(
    String vaccineCode, String vaccineName, int doseNumber, int recommendedAgeDays) {}
