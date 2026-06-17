package br.com.crescer.backend.growth.lms;

import br.com.crescer.backend.patient.BiologicalSex;
import jakarta.annotation.PostConstruct;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Tabelas de referência LMS da OMS, carregadas de CSV no classpath ({@code who/<indicador>-<sexo>
 * .csv}, colunas {@code age_days,L,M,S}). Para uma idade entre dois pontos da tabela, interpola L,
 * M e S linearmente. Fora da faixa coberta, não devolve resultado (não extrapola dado clínico).
 *
 * <p>Os CSV versionados são uma AMOSTRA reduzida; as tabelas oficiais completas da OMS devem ser
 * carregadas e conferidas antes do uso com paciente real (ver claude.md §8).
 */
@Component
public class WhoGrowthReference {

  private static final Logger LOG = LoggerFactory.getLogger(WhoGrowthReference.class);

  // (indicador, sexo) -> (idade em dias -> LMS), idades ordenadas para interpolação.
  private final Map<String, NavigableMap<Integer, LmsParameters>> tables =
      new ConcurrentHashMap<>();

  @PostConstruct
  void loadTables() {
    for (GrowthIndicator indicator : GrowthIndicator.values()) {
      for (BiologicalSex sex : BiologicalSex.values()) {
        load(indicator, sex);
      }
    }
  }

  /** LMS interpolado para o indicador/sexo na idade dada; vazio se fora da faixa ou sem tabela. */
  public Optional<LmsParameters> lmsFor(GrowthIndicator indicator, BiologicalSex sex, int ageDays) {
    NavigableMap<Integer, LmsParameters> table = tables.get(key(indicator, sex));
    if (table == null || table.isEmpty()) {
      return Optional.empty();
    }
    LmsParameters exact = table.get(ageDays);
    if (exact != null) {
      return Optional.of(exact);
    }
    Map.Entry<Integer, LmsParameters> low = table.floorEntry(ageDays);
    Map.Entry<Integer, LmsParameters> high = table.ceilingEntry(ageDays);
    if (low == null || high == null) {
      return Optional.empty();
    }
    return Optional.of(interpolate(ageDays, low, high));
  }

  /** Par (idade em dias, LMS) de um ponto tabelado, base para desenhar a curva de referência. */
  public record AgeLms(int ageDays, LmsParameters lms) {}

  /**
   * Pontos tabelados (ordenados por idade) do indicador/sexo, para traçar as linhas de percentil da
   * curva. Lista vazia se não houver tabela carregada.
   */
  public List<AgeLms> pointsFor(GrowthIndicator indicator, BiologicalSex sex) {
    NavigableMap<Integer, LmsParameters> table = tables.get(key(indicator, sex));
    if (table == null) {
      return List.of();
    }
    return table.entrySet().stream().map(e -> new AgeLms(e.getKey(), e.getValue())).toList();
  }

  private static LmsParameters interpolate(
      int ageDays, Map.Entry<Integer, LmsParameters> low, Map.Entry<Integer, LmsParameters> high) {
    double span = high.getKey() - low.getKey();
    double t = span == 0 ? 0 : (ageDays - low.getKey()) / span;
    LmsParameters a = low.getValue();
    LmsParameters b = high.getValue();
    return new LmsParameters(
        a.l() + t * (b.l() - a.l()), a.m() + t * (b.m() - a.m()), a.s() + t * (b.s() - a.s()));
  }

  private void load(GrowthIndicator indicator, BiologicalSex sex) {
    String path = "who/" + indicator.fileName() + "-" + sexName(sex) + ".csv";
    ClassPathResource resource = new ClassPathResource(path);
    if (!resource.exists()) {
      LOG.warn("Tabela de referência ausente: {} (curva {} ficará indisponível)", path, indicator);
      return;
    }
    NavigableMap<Integer, LmsParameters> table = new TreeMap<>();
    try (InputStream in = resource.getInputStream();
        BufferedReader reader =
            new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
      for (String line = reader.readLine(); line != null; line = reader.readLine()) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("age_days")) {
          continue;
        }
        String[] cols = trimmed.split(",");
        table.put(
            Integer.parseInt(cols[0].trim()),
            new LmsParameters(
                Double.parseDouble(cols[1].trim()),
                Double.parseDouble(cols[2].trim()),
                Double.parseDouble(cols[3].trim())));
      }
    } catch (IOException | NumberFormatException e) {
      throw new IllegalStateException("Falha ao carregar tabela de referência " + path, e);
    }
    tables.put(key(indicator, sex), table);
    int points = table.size();
    LOG.info("Tabela de crescimento carregada: {} ({} pontos)", path, points);
  }

  private static String key(GrowthIndicator indicator, BiologicalSex sex) {
    return indicator.name() + ":" + sex.name();
  }

  private static String sexName(BiologicalSex sex) {
    return sex.name().toLowerCase(Locale.ROOT);
  }
}
