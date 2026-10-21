package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.BillingSummaryResponse;
import br.com.crescer.backend.billing.dto.ChargeResponse;
import br.com.crescer.backend.billing.dto.CreateChargeRequest;
import br.com.crescer.backend.billing.dto.RegisterPaymentRequest;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.tenant.TenantContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Contas a receber da clínica: listar, lançar (manual), registrar pagamento (emitindo o recibo),
 * cancelar e estornar. Escopado por clínica e, para o médico, pelos pacientes vinculados a ele
 * (P-06) — vale para a busca por id, as listas e os totais do painel. Cobrança paga é imutável — a
 * correção é o estorno (RN-05/P-05), que anula o recibo.
 */
@Service
public class ChargeService {

  private final ChargeRepository charges;
  private final PatientAccessService patientAccess;
  private final ServiceTypeRepository serviceTypes;
  private final ClinicRepository clinics;
  private final ReceiptService receipts;

  public ChargeService(
      ChargeRepository charges,
      PatientAccessService patientAccess,
      ServiceTypeRepository serviceTypes,
      ClinicRepository clinics,
      ReceiptService receipts) {
    this.charges = charges;
    this.patientAccess = patientAccess;
    this.serviceTypes = serviceTypes;
    this.clinics = clinics;
    this.receipts = receipts;
  }

  /**
   * Lista as cobranças conforme o filtro: por paciente (prontuário), pagas numa janela (recebidos)
   * ou pendentes (a receber, padrão).
   */
  @Transactional(readOnly = true)
  public List<ChargeResponse> list(ChargeStatus status, UUID patientId, Instant from, Instant to) {
    if (patientId != null) {
      patientAccess.requireAccessible(patientId);
      return respondList(charges.findByPatient(patientId));
    }
    Optional<UUID> doctor = patientAccess.doctorScope();
    List<Charge> found;
    if (status == ChargeStatus.PAID) {
      Instant f = from != null ? from : Instant.EPOCH;
      Instant t = to != null ? to : Instant.now();
      found =
          doctor
              .map(d -> charges.findPaidBetweenForDoctor(f, t, d))
              .orElseGet(() -> charges.findPaidBetween(f, t));
    } else {
      found =
          doctor
              .map(d -> charges.findByStatusForDoctor(ChargeStatus.PENDING, d))
              .orElseGet(() -> charges.findByStatus(ChargeStatus.PENDING));
    }
    return respondList(found);
  }

  @Transactional
  public ChargeResponse create(CreateChargeRequest request, UUID createdBy) {
    Patient patient = scopedPatient(request.patientId());
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    ServiceType serviceType =
        request.serviceTypeId() == null ? null : scopedServiceType(request.serviceTypeId());
    Charge charge =
        charges.save(
            new Charge(
                clinic,
                patient,
                null,
                serviceType,
                request.description(),
                request.amount(),
                request.notes(),
                createdBy));
    return ChargeMapper.toResponse(charge, null);
  }

  @Transactional
  public ChargeResponse pay(UUID id, RegisterPaymentRequest request, UUID issuedBy) {
    Charge charge = scopedCharge(id);
    Instant paidAt = request.paidAt() != null ? request.paidAt() : Instant.now();
    try {
      charge.registerPayment(
          request.method(),
          paidAt,
          request.payerName(),
          request.payerDocument(),
          request.installments());
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    Receipt receipt = receipts.issue(charge, issuedBy);
    return ChargeMapper.toResponse(charge, receipt);
  }

  @Transactional
  public ChargeResponse cancel(UUID id) {
    Charge charge = scopedCharge(id);
    try {
      charge.cancel();
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    return ChargeMapper.toResponse(charge, null);
  }

  @Transactional
  public ChargeResponse reverse(UUID id) {
    Charge charge = scopedCharge(id);
    try {
      charge.reverse();
    } catch (IllegalStateException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
    receipts.voidForCharge(charge.getId());
    return respond(charge);
  }

  /**
   * Números do painel numa janela: recebido, pendente, quantidade de recebimentos e ticket médio.
   */
  @Transactional(readOnly = true)
  public BillingSummaryResponse summary(Instant from, Instant to) {
    Optional<UUID> doctor = patientAccess.doctorScope();
    BigDecimal received =
        doctor
            .map(d -> charges.sumReceivedBetweenForDoctor(from, to, d))
            .orElseGet(() -> charges.sumReceivedBetween(from, to));
    BigDecimal pending = doctor.map(charges::sumPendingForDoctor).orElseGet(charges::sumPending);
    long count =
        doctor
            .map(d -> charges.countReceivedBetweenForDoctor(from, to, d))
            .orElseGet(() -> charges.countReceivedBetween(from, to));
    BigDecimal average =
        count > 0
            ? received.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;
    return new BillingSummaryResponse(from, to, received, pending, count, average);
  }

  private List<ChargeResponse> respondList(List<Charge> found) {
    Map<UUID, Receipt> receiptsByCharge =
        receipts.byChargeIds(found.stream().map(Charge::getId).toList());
    return found.stream()
        .map(c -> ChargeMapper.toResponse(c, receiptsByCharge.get(c.getId())))
        .toList();
  }

  private ChargeResponse respond(Charge charge) {
    Receipt receipt = receipts.byChargeIds(List.of(charge.getId())).get(charge.getId());
    return ChargeMapper.toResponse(charge, receipt);
  }

  /** Cobrança da clínica cujo paciente o ator alcança; fora disso, 404 da própria cobrança. */
  private Charge scopedCharge(UUID id) {
    return charges
        .findScopedById(id)
        .filter(c -> patientAccess.canAccess(c.getPatient().getId()))
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cobrança não encontrada."));
  }

  private Patient scopedPatient(UUID patientId) {
    return patientAccess.requireAccessible(patientId);
  }

  private ServiceType scopedServiceType(UUID serviceTypeId) {
    return serviceTypes
        .findScopedById(serviceTypeId)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Tipo de atendimento inválido."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
