package br.com.crescer.backend.medication;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Cliente do serviço RxTerms da NLM (autocomplete de nome de medicamento). Só busca o NOME — a dose
 * é decisão do médico (RN-11/12). O destino é fixo (a única URL permitida): essa é a allowlist
 * anti-SSRF (A01). Falha fechada: qualquer erro/timeout devolve lista vazia, sem quebrar o fluxo.
 */
@Component
public class MedicationSearchClient {

  private static final Logger LOG = LoggerFactory.getLogger(MedicationSearchClient.class);

  private final RestClient client;
  private final ObjectMapper objectMapper;

  public MedicationSearchClient(
      @Value("${crescer.medication.base-url}") String baseUrl, ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
    // Folga para o primeiro handshake TLS num JVM frio (entropia/cold start em container); as
    // chamadas seguintes são rápidas. Mesmo estourando, a falha é fechada (lista vazia).
    SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(4));
    factory.setReadTimeout(Duration.ofSeconds(6));
    this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
  }

  /** Busca nomes de medicamentos que casam com o termo. Lista vazia em qualquer falha. */
  public List<String> search(String term, int maxResults) {
    try {
      String body =
          client
              .get()
              .uri(
                  uri ->
                      uri.path("/api/rxterms/v3/search")
                          .queryParam("terms", term)
                          .queryParam("maxList", maxResults)
                          .build())
              .retrieve()
              .body(String.class);
      return parseNames(objectMapper.readTree(body));
    } catch (RuntimeException | JsonProcessingException e) {
      // Falha fechada: o autocomplete é conveniência; sem ele o médico digita livremente.
      LOG.debug("Busca de medicamento indisponível para '{}'", term, e);
      return List.of();
    }
  }

  /**
   * Extrai os nomes da resposta do RxTerms: {@code [total, [codes], extra, [[nome], ...]]}. O
   * quarto elemento traz as linhas de exibição; o nome é a primeira coluna de cada linha.
   */
  static List<String> parseNames(JsonNode root) {
    if (root == null || !root.isArray() || root.size() < 4) {
      return List.of();
    }
    JsonNode rows = root.get(3);
    if (rows == null || !rows.isArray()) {
      return List.of();
    }
    Set<String> names = new LinkedHashSet<>();
    for (JsonNode row : rows) {
      JsonNode name = row.isArray() ? row.get(0) : row;
      if (name != null && name.isTextual() && !name.asText().isBlank()) {
        names.add(name.asText());
      }
    }
    return new ArrayList<>(names);
  }
}
