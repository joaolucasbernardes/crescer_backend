package br.com.crescer.backend.medication;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Parsing da resposta do RxTerms: extrai os nomes e falha fechada em formato inesperado. */
class MedicationSearchClientTest {

  private final JsonMapper mapper = new JsonMapper();

  private JsonNode read(String json) {
    return mapper.readTree(json);
  }

  @Test
  void extractsNamesFromRxTermsShape() {
    String body = "[2,[\"A\",\"B\"],null,[[\"Amoxicilina (oral)\"],[\"Amoxicilina (suspensão)\"]]]";

    assertThat(MedicationSearchClient.parseNames(read(body)))
        .containsExactly("Amoxicilina (oral)", "Amoxicilina (suspensão)");
  }

  @Test
  void deduplicatesAndIgnoresBlankNames() {
    String body = "[3,[],null,[[\"Dipirona\"],[\"\"],[\"Dipirona\"]]]";

    assertThat(MedicationSearchClient.parseNames(read(body))).containsExactly("Dipirona");
  }

  @Test
  void returnsEmptyForUnexpectedShape() {
    assertThat(MedicationSearchClient.parseNames(read("{\"error\":\"nope\"}"))).isEmpty();
    assertThat(MedicationSearchClient.parseNames(read("[1,2]"))).isEmpty();
    assertThat(MedicationSearchClient.parseNames(null)).isEmpty();
  }
}
