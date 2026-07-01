package br.com.crescer.backend.medication;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Autocomplete de nome de medicamento para a calculadora de dose. Ato médico (RN-03): restrito a
 * médico/admin. Devolve apenas nomes — a dose por peso é sempre informada e confirmada pelo médico.
 */
@RestController
@RequestMapping("/api/v1/medications")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class MedicationController {

  private final MedicationSearchService service;

  public MedicationController(MedicationSearchService service) {
    this.service = service;
  }

  @GetMapping
  public List<String> search(@RequestParam(name = "q", required = false) String q) {
    return service.search(q);
  }
}
