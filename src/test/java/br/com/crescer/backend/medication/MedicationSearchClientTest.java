package br.com.crescer.backend.medication;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/** Parsing da resposta do RxTerms: extrai os nomes e falha fechada em formato inesperado. */
class MedicationSearchClientTest {

  private final ObjectMapper mapper = new ObjectMapper();

  private com.fasterxml.jackson.databind.JsonNode read(String json) throws JsonProcessingException {
    return mapper.readTree(json);
  }

  @Test
  void extractsNamesFromRxTermsShape() throws JsonProcessingException {
    String body = "[2,[\"A\",\"B\"],null,[[\"Amoxicilina (oral)\"],[\"Amoxicilina (suspensão)\"]]]";

    assertThat(MedicationSearchClient.parseNames(read(body)))
        .containsExactly("Amoxicilina (oral)", "Amoxicilina (suspensão)");
  }

  @Test
  void deduplicatesAndIgnoresBlankNames() throws JsonProcessingException {
    String body = "[3,[],null,[[\"Dipirona\"],[\"\"],[\"Dipirona\"]]]";

    assertThat(MedicationSearchClient.parseNames(read(body))).containsExactly("Dipirona");
  }

  @Test
  void returnsEmptyForUnexpectedShape() throws JsonProcessingException {
    assertThat(MedicationSearchClient.parseNames(read("{\"error\":\"nope\"}"))).isEmpty();
    assertThat(MedicationSearchClient.parseNames(read("[1,2]"))).isEmpty();
    assertThat(MedicationSearchClient.parseNames(null)).isEmpty();
  }
}
