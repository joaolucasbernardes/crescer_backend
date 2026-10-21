package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.ReceiptResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.PatientAccessService;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Emissão e consulta de recibos. Emitir acontece dentro da transação do pagamento (o número
 * sequencial da clínica é obtido sob trava, sem colisão). Estornar a cobrança anula o recibo. A
 * consulta é escopada pela clínica e pelo paciente da cobrança: o médico só vê recibos dos
 * pacientes vinculados a ele (P-06).
 */
@Service
public class ReceiptService {

  private final ReceiptRepository receipts;
  private final ReceiptCounterRepository counters;
  private final PatientAccessService patientAccess;

  public ReceiptService(
      ReceiptRepository receipts,
      ReceiptCounterRepository counters,
      PatientAccessService patientAccess) {
    this.receipts = receipts;
    this.counters = counters;
    this.patientAccess = patientAccess;
  }

  /** Emite o recibo de uma cobrança paga, com o próximo número sequencial da clínica. */
  Receipt issue(Charge charge, UUID issuedBy) {
    Clinic clinic = charge.getClinic();
    long number = nextNumber(clinic.getId());
    Receipt receipt =
        new Receipt(
            clinic, charge, number, Instant.now(), charge.getPatient().getFullName(), issuedBy);
    return receipts.save(receipt);
  }

  /** Anula o recibo de uma cobrança estornada, se houver. */
  void voidForCharge(UUID chargeId) {
    receipts.findByChargeId(chargeId).ifPresent(r -> r.voidReceipt(Instant.now()));
  }

  /** Recibos indexados por cobrança — para anexar o número às listagens sem N+1. */
  Map<UUID, Receipt> byChargeIds(Collection<UUID> chargeIds) {
    if (chargeIds.isEmpty()) {
      return Map.of();
    }
    return receipts.findByChargeIds(chargeIds).stream()
        .collect(Collectors.toMap(r -> r.getCharge().getId(), r -> r));
  }

  @Transactional(readOnly = true)
  public ReceiptResponse getById(UUID id) {
    return receipts
        .findScopedById(id)
        .filter(this::accessible)
        .map(ReceiptMapper::toResponse)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recibo não encontrado."));
  }

  @Transactional(readOnly = true)
  public ReceiptResponse getForCharge(UUID chargeId) {
    return receipts
        .findByChargeId(chargeId)
        .filter(this::accessible)
        .map(ReceiptMapper::toResponse)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recibo não encontrado."));
  }

  /** O recibo traz nome e documento do pagador: só para quem alcança o paciente da cobrança. */
  private boolean accessible(Receipt receipt) {
    return patientAccess.canAccess(receipt.getCharge().getPatient().getId());
  }

  private long nextNumber(UUID clinicId) {
    ReceiptCounter counter =
        counters
            .findByClinicIdForUpdate(clinicId)
            .orElseGet(() -> counters.save(new ReceiptCounter(clinicId)));
    return counter.next();
  }
}
