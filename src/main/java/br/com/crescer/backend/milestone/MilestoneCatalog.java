package br.com.crescer.backend.milestone;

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
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Catálogo de marcos do desenvolvimento (base Caderneta da Criança/SBP), carregado de CSV no
 * classpath ({@code milestone/catalog.csv}, colunas {@code
 * code,domain,description,limit_age_days}).
 *
 * <p>O CSV versionado é uma AMOSTRA: confira e ajuste as idades-limite conforme a referência
 * clínica vigente antes do uso com paciente real (claude.md §8).
 */
@Component
public class MilestoneCatalog {

  private static final Logger LOG = LoggerFactory.getLogger(MilestoneCatalog.class);
  private static final String PATH = "milestone/catalog.csv";

  private volatile List<MilestoneRef> catalogedMilestones = List.of();

  @PostConstruct
  void load() {
    ClassPathResource resource = new ClassPathResource(PATH);
    if (!resource.exists()) {
      LOG.warn("Catálogo de marcos ausente: {} (painel de marcos ficará vazio)", PATH);
      return;
    }
    List<MilestoneRef> parsed = new ArrayList<>();
    try (InputStream in = resource.getInputStream();
        BufferedReader reader =
            new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      for (String line = reader.readLine(); line != null; line = reader.readLine()) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("code,")) {
          continue;
        }
        String[] cols = trimmed.split(",");
        parsed.add(
            new MilestoneRef(
                cols[0].trim(),
                MilestoneDomain.valueOf(cols[1].trim().toUpperCase(Locale.ROOT)),
                cols[2].trim(),
                Integer.parseInt(cols[3].trim())));
      }
    } catch (IOException | NumberFormatException e) {
      throw new IllegalStateException("Falha ao carregar o catálogo de marcos " + PATH, e);
    }
    parsed.sort(
        Comparator.comparingInt(MilestoneRef::limitAgeDays).thenComparing(MilestoneRef::code));
    this.catalogedMilestones = Collections.unmodifiableList(parsed);
    int count = parsed.size();
    LOG.info("Catálogo de marcos carregado: {} marcos", count);
  }

  /** Marcos do catálogo, ordenados por idade-limite. */
  public List<MilestoneRef> milestones() {
    return catalogedMilestones;
  }
}
