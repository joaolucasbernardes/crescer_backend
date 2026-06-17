package br.com.crescer.backend.dose;

import br.com.crescer.backend.dose.dto.DoseCalculationRequest;
import br.com.crescer.backend.dose.dto.DoseCalculationResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Calculadora de dose por peso. Só o médico calcula dose (prescrição é ato médico, RN-03); o
 * resultado já traz as alergias do paciente para alerta (RN-12). Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/dose-calculations")
@PreAuthorize("hasRole('MEDICO')")
public class DoseCalculationController {

  private final DoseCalculationService service;

  public DoseCalculationController(DoseCalculationService service) {
    this.service = service;
  }

  @PostMapping
  public DoseCalculationResponse calculate(
      @PathVariable UUID patientId, @Valid @RequestBody DoseCalculationRequest request) {
    return service.calculate(patientId, request);
  }
}
