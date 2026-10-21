package br.com.crescer.backend.education;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Catálogo de conteúdo educativo por idade, carregado de {@code education/content.json} no
 * classpath. É material editorial (não dado de paciente). A AMOSTRA versionada deve ser revisada
 * por profissional antes de ir ao ar.
 */
@Component
public class EducationalContentCatalog {

  private static final Logger LOG = LoggerFactory.getLogger(EducationalContentCatalog.class);
  private static final String PATH = "education/content.json";

  private final ObjectMapper objectMapper;
  private volatile List<EducationalContent> contents = List.of();

  public EducationalContentCatalog(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  @PostConstruct
  void load() {
    ClassPathResource resource = new ClassPathResource(PATH);
    if (!resource.exists()) {
      LOG.warn("Conteúdo educativo ausente: {} (catálogo ficará vazio)", PATH);
      return;
    }
    try (InputStream in = resource.getInputStream()) {
      this.contents = List.of(objectMapper.readValue(in, EducationalContent[].class));
    } catch (IOException | JacksonException e) {
      throw new IllegalStateException("Falha ao carregar conteúdo educativo " + PATH, e);
    }
    int count = contents.size();
    LOG.info("Conteúdo educativo carregado: {} itens", count);
  }

  /** Conteúdos aplicáveis à idade dada (em dias). */
  public List<EducationalContent> forAge(int ageDays) {
    return contents.stream()
        .filter(c -> ageDays >= c.minAgeDays() && ageDays <= c.maxAgeDays())
        .toList();
  }

  /** Apenas para uso em testes da camada de carregamento. */
  List<EducationalContent> all() {
    return Arrays.asList(contents.toArray(new EducationalContent[0]));
  }
}
