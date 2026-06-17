package br.com.crescer.backend.vaccine;

import java.time.LocalDate;

/** Referência mínima de uma dose já aplicada, para o cálculo de situação. */
public record AppliedDoseRef(String vaccineCode, int doseNumber, LocalDate appliedOn) {}
