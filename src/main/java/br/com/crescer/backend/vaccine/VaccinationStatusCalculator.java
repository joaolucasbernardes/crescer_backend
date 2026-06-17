package br.com.crescer.backend.vaccine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Calcula a situação vacinal da criança (RN-08/09): para cada dose do calendário, define a data
 * prevista (nascimento + idade recomendada) e o estado — aplicada, agendada, a fazer (DUE) ou
 * atrasada (OVERDUE). É só cálculo de calendário, não recomendação clínica individual.
 */
@Component
public class VaccinationStatusCalculator {

  /** Janela após a data prevista em que a dose ainda é considerada "a fazer" e não "atrasada". */
  private static final int GRACE_DAYS = 30;

  public List<DoseStatusLine> compute(
      LocalDate birthDate,
      LocalDate today,
      List<ScheduledDose> schedule,
      List<AppliedDoseRef> applied) {
    List<DoseStatusLine> lines = new ArrayList<>(schedule.size());
    for (ScheduledDose dose : schedule) {
      LocalDate dueDate = birthDate.plusDays(dose.recommendedAgeDays());
      AppliedDoseRef match = findApplied(applied, dose);
      DoseStatus status = status(today, dueDate, match);
      LocalDate appliedOn = match == null ? null : match.appliedOn();
      lines.add(
          new DoseStatusLine(
              dose.vaccineCode(),
              dose.vaccineName(),
              dose.doseNumber(),
              dueDate,
              status,
              appliedOn));
    }
    return lines;
  }

  private static DoseStatus status(LocalDate today, LocalDate dueDate, AppliedDoseRef match) {
    if (match != null) {
      return DoseStatus.APPLIED;
    }
    if (today.isBefore(dueDate)) {
      return DoseStatus.SCHEDULED;
    }
    if (!today.isAfter(dueDate.plusDays(GRACE_DAYS))) {
      return DoseStatus.DUE;
    }
    return DoseStatus.OVERDUE;
  }

  private static AppliedDoseRef findApplied(List<AppliedDoseRef> applied, ScheduledDose dose) {
    return applied.stream()
        .filter(
            a -> a.vaccineCode().equals(dose.vaccineCode()) && a.doseNumber() == dose.doseNumber())
        .findFirst()
        .orElse(null);
  }
}
