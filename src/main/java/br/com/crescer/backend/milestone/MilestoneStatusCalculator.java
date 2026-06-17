package br.com.crescer.backend.milestone;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Calcula a situação dos marcos do desenvolvimento da criança: atingido, dentro do esperado ou
 * atenção (passou da idade-limite sem atingir). É só sinalização por idade — não é diagnóstico.
 */
@Component
public class MilestoneStatusCalculator {

  public List<MilestoneStatusLine> compute(
      int childAgeDays, List<MilestoneRef> catalog, List<AchievedMilestoneRef> achieved) {
    List<MilestoneStatusLine> lines = new ArrayList<>(catalog.size());
    for (MilestoneRef ref : catalog) {
      AchievedMilestoneRef match = findAchieved(achieved, ref.code());
      MilestoneStatus status = status(childAgeDays, ref, match);
      LocalDate achievedOn = match == null ? null : match.achievedOn();
      lines.add(
          new MilestoneStatusLine(
              ref.code(), ref.domain(), ref.description(), ref.limitAgeDays(), status, achievedOn));
    }
    return lines;
  }

  private static MilestoneStatus status(
      int childAgeDays, MilestoneRef ref, AchievedMilestoneRef m) {
    if (m != null) {
      return MilestoneStatus.ACHIEVED;
    }
    return childAgeDays <= ref.limitAgeDays()
        ? MilestoneStatus.ON_TRACK
        : MilestoneStatus.ATTENTION;
  }

  private static AchievedMilestoneRef findAchieved(
      List<AchievedMilestoneRef> achieved, String code) {
    return achieved.stream().filter(a -> a.code().equals(code)).findFirst().orElse(null);
  }
}
