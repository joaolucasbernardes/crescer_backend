package br.com.crescer.backend.vaccine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cálculo de situação vacinal (RN-08/09): em dia, a fazer, atrasada, aplicada. */
class VaccinationStatusCalculatorTest {

  private final VaccinationStatusCalculator calculator = new VaccinationStatusCalculator();

  private static final LocalDate BIRTH = LocalDate.of(2024, 1, 1);
  // Dose prevista para 60 dias de vida -> 2024-03-01.
  private static final List<ScheduledDose> SCHEDULE =
      List.of(new ScheduledDose("PENTA", "Pentavalente", 1, 60));

  @Test
  void scheduledWhenAgeNotReached() {
    List<DoseStatusLine> lines =
        calculator.compute(BIRTH, LocalDate.of(2024, 2, 1), SCHEDULE, List.of());

    assertThat(lines)
        .singleElement()
        .satisfies(
            line -> {
              assertThat(line.dueDate()).isEqualTo(LocalDate.of(2024, 3, 1));
              assertThat(line.status()).isEqualTo(DoseStatus.SCHEDULED);
            });
  }

  @Test
  void dueWithinGraceWindow() {
    List<DoseStatusLine> lines =
        calculator.compute(BIRTH, LocalDate.of(2024, 3, 15), SCHEDULE, List.of());

    assertThat(lines.get(0).status()).isEqualTo(DoseStatus.DUE);
  }

  @Test
  void overduePastGraceWindow() {
    List<DoseStatusLine> lines =
        calculator.compute(BIRTH, LocalDate.of(2024, 5, 1), SCHEDULE, List.of());

    assertThat(lines.get(0).status()).isEqualTo(DoseStatus.OVERDUE);
  }

  @Test
  void appliedWhenDoseRecorded() {
    List<AppliedDoseRef> applied =
        List.of(new AppliedDoseRef("PENTA", 1, LocalDate.of(2024, 3, 5)));

    List<DoseStatusLine> lines =
        calculator.compute(BIRTH, LocalDate.of(2024, 6, 1), SCHEDULE, applied);

    assertThat(lines.get(0).status()).isEqualTo(DoseStatus.APPLIED);
    assertThat(lines.get(0).appliedOn()).isEqualTo(LocalDate.of(2024, 3, 5));
  }

  @Test
  void matchesDoseNumberNotJustVaccine() {
    // Aplicada a 1ª dose; a 2ª (mesmo código, outra dose) permanece pendente.
    List<ScheduledDose> twoDoses =
        List.of(
            new ScheduledDose("PENTA", "Pentavalente", 1, 60),
            new ScheduledDose("PENTA", "Pentavalente", 2, 120));
    List<AppliedDoseRef> applied =
        List.of(new AppliedDoseRef("PENTA", 1, LocalDate.of(2024, 3, 5)));

    List<DoseStatusLine> lines =
        calculator.compute(BIRTH, LocalDate.of(2024, 3, 20), twoDoses, applied);

    // Dose 1 aplicada; dose 2 (vence aos 120 dias, 2024-04-30) ainda não chegou -> agendada.
    assertThat(lines)
        .extracting(DoseStatusLine::status)
        .containsExactly(DoseStatus.APPLIED, DoseStatus.SCHEDULED);
  }
}
