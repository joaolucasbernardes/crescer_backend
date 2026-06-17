package br.com.crescer.backend.vaccine;

import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Calendário vacinal de referência (base PNI, com camada configurável da SBP — RN-08), carregado de
 * CSV no classpath ({@code vaccine/schedule.csv}, colunas {@code
 * vaccine_code,vaccine_name,dose_number,recommended_age_days}).
 *
 * <p>O CSV versionado é uma AMOSTRA: confira e atualize conforme o calendário PNI/SBP vigente antes
 * do uso com paciente real (claude.md §8/§10).
 */
@Component
public class VaccineSchedule {

  private static final Logger LOG = LoggerFactory.getLogger(VaccineSchedule.class);
  private static final String PATH = "vaccine/schedule.csv";

  private volatile List<ScheduledDose> scheduledDoses = List.of();

  @PostConstruct
  void load() {
    ClassPathResource resource = new ClassPathResource(PATH);
    if (!resource.exists()) {
      LOG.warn("Calendário vacinal ausente: {} (situação vacinal ficará vazia)", PATH);
      return;
    }
    List<ScheduledDose> parsed = new ArrayList<>();
    try (InputStream in = resource.getInputStream();
        BufferedReader reader =
            new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      for (String line = reader.readLine(); line != null; line = reader.readLine()) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("vaccine_code")) {
          continue;
        }
        String[] cols = trimmed.split(",");
        parsed.add(
            new ScheduledDose(
                cols[0].trim(),
                cols[1].trim(),
                Integer.parseInt(cols[2].trim()),
                Integer.parseInt(cols[3].trim())));
      }
    } catch (IOException | NumberFormatException e) {
      throw new IllegalStateException("Falha ao carregar o calendário vacinal " + PATH, e);
    }
    parsed.sort(
        Comparator.comparingInt(ScheduledDose::recommendedAgeDays)
            .thenComparing(ScheduledDose::vaccineCode)
            .thenComparingInt(ScheduledDose::doseNumber));
    this.scheduledDoses = Collections.unmodifiableList(parsed);
    int count = parsed.size();
    LOG.info("Calendário vacinal carregado: {} doses previstas", count);
  }

  /** Doses previstas no calendário, ordenadas por idade recomendada. */
  public List<ScheduledDose> doses() {
    return scheduledDoses;
  }
}
