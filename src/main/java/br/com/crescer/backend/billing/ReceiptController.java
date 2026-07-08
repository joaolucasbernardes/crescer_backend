package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.ReceiptResponse;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consulta de recibos, para exibir/imprimir. Restrito à equipe clínica e isolado por clínica
 * (P-06): recibo de outra clínica retorna 404, não vaza.
 */
@RestController
@RequestMapping("/api/v1/billing")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class ReceiptController {

  private final ReceiptService service;

  public ReceiptController(ReceiptService service) {
    this.service = service;
  }

  @GetMapping("/receipts/{id}")
  public ReceiptResponse get(@PathVariable UUID id) {
    return service.getById(id);
  }

  @GetMapping("/charges/{chargeId}/receipt")
  public ReceiptResponse getForCharge(@PathVariable UUID chargeId) {
    return service.getForCharge(chargeId);
  }
}
