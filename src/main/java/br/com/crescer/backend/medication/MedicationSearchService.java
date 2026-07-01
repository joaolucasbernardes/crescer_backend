package br.com.crescer.backend.medication;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Autocomplete de nome de medicamento. Só sugere o nome (a dose é do médico). Pode ser desligado
 * por configuração; exige um termo mínimo para não consultar a API externa à toa.
 */
@Service
public class MedicationSearchService {

  private static final int MIN_TERM_LENGTH = 2;

  private final MedicationSearchClient client;
  private final boolean enabled;
  private final int maxResults;

  public MedicationSearchService(
      MedicationSearchClient client,
      @Value("${crescer.medication.enabled}") boolean enabled,
      @Value("${crescer.medication.max-results}") int maxResults) {
    this.client = client;
    this.enabled = enabled;
    this.maxResults = maxResults;
  }

  public List<String> search(String term) {
    if (!enabled || term == null) {
      return List.of();
    }
    String trimmed = term.trim();
    if (trimmed.length() < MIN_TERM_LENGTH) {
      return List.of();
    }
    return client.search(trimmed, maxResults);
  }
}
