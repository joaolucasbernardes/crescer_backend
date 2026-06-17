package br.com.crescer.backend.milestone;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Situação dos marcos do desenvolvimento: atingido, no esperado, atenção. */
class MilestoneStatusCalculatorTest {

  private final MilestoneStatusCalculator calculator = new MilestoneStatusCalculator();

  private static final List<MilestoneRef> CATALOG =
      List.of(
          new MilestoneRef("SIT", MilestoneDomain.MOTOR, "Senta sem apoio", 300),
          new MilestoneRef("WALK", MilestoneDomain.MOTOR, "Anda sozinho", 540));

  @Test
  void onTrackBeforeLimitAge() {
    // 200 dias de vida: ambos os marcos ainda dentro do esperado.
    List<MilestoneStatusLine> lines = calculator.compute(200, CATALOG, List.of());

    assertThat(lines)
        .extracting(MilestoneStatusLine::status)
        .containsExactly(MilestoneStatus.ON_TRACK, MilestoneStatus.ON_TRACK);
  }

  @Test
  void attentionPastLimitAgeWhenNotAchieved() {
    // 400 dias: passou do limite de SIT (300), ainda dentro do de WALK (540).
    List<MilestoneStatusLine> lines = calculator.compute(400, CATALOG, List.of());

    assertThat(lines)
        .extracting(MilestoneStatusLine::status)
        .containsExactly(MilestoneStatus.ATTENTION, MilestoneStatus.ON_TRACK);
  }

  @Test
  void achievedTakesPrecedenceOverAge() {
    // 400 dias, mas SIT já registrado -> ACHIEVED, não ATTENTION.
    List<AchievedMilestoneRef> achieved =
        List.of(new AchievedMilestoneRef("SIT", LocalDate.of(2024, 1, 1)));

    List<MilestoneStatusLine> lines = calculator.compute(400, CATALOG, achieved);

    assertThat(lines)
        .extracting(MilestoneStatusLine::status)
        .containsExactly(MilestoneStatus.ACHIEVED, MilestoneStatus.ON_TRACK);
    assertThat(lines.get(0).achievedOn()).isEqualTo(LocalDate.of(2024, 1, 1));
  }
}
