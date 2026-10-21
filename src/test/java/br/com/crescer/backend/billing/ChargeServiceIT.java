package br.com.crescer.backend.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.billing.dto.ChargeResponse;
import br.com.crescer.backend.billing.dto.RegisterPaymentRequest;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Pagamento e recibo: pagar emite recibo com número sequencial por clínica, cobrança paga é
 * imutável e o estorno anula o recibo. Roda no CI (Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class ChargeServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private ChargeRepository charges;
  @Autowired private ReceiptRepository receipts;
  @Autowired private ReceiptCounterRepository counters;
  @Autowired private ServiceTypeRepository serviceTypes;
  @Autowired private ClinicRepository clinics;

  private ChargeService service;
  private UUID firstChargeId;
  private UUID secondChargeId;

  @BeforeEach
  void seed() {
    // O acesso ao paciente (vínculo, P-06) é coberto por PatientLinkEnforcementIT; aqui ele é
    // liberado para isolar numeração, imutabilidade e estorno.
    PatientAccessService access = mock(PatientAccessService.class);
    when(access.canAccess(any())).thenReturn(true);
    ReceiptService receiptService = new ReceiptService(receipts, counters, access);
    service = new ChargeService(charges, access, serviceTypes, clinics, receiptService);

    Clinic clinic = em.persist(new Clinic("Clínica"));
    Patient patient =
        em.persist(new Patient(clinic, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));
    Charge first =
        em.persist(
            new Charge(
                clinic, patient, null, null, "Consulta", new BigDecimal("150.00"), null, null));
    Charge second =
        em.persist(
            new Charge(
                clinic, patient, null, null, "Retorno", new BigDecimal("100.00"), null, null));
    em.flush();
    em.clear();

    firstChargeId = first.getId();
    secondChargeId = second.getId();
  }

  @Test
  void payingIssuesSequentialReceipts() {
    ChargeResponse first = pay(firstChargeId, PaymentMethod.PIX);
    ChargeResponse second = pay(secondChargeId, PaymentMethod.CASH);

    assertThat(first.status()).isEqualTo(ChargeStatus.PAID);
    assertThat(first.receiptNumber()).isEqualTo(1L);
    assertThat(second.receiptNumber()).isEqualTo(2L);
  }

  @Test
  void payingAPaidChargeIsRejected() {
    pay(firstChargeId, PaymentMethod.PIX);

    assertThatThrownBy(() -> pay(firstChargeId, PaymentMethod.PIX))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void reverseVoidsTheReceipt() {
    pay(firstChargeId, PaymentMethod.PIX);

    service.reverse(firstChargeId);

    assertThat(charges.findScopedById(firstChargeId).orElseThrow().getStatus())
        .isEqualTo(ChargeStatus.CANCELLED);
    assertThat(receipts.findByChargeId(firstChargeId).orElseThrow().getVoidedAt()).isNotNull();
  }

  private ChargeResponse pay(UUID chargeId, PaymentMethod method) {
    return service.pay(
        chargeId,
        new RegisterPaymentRequest(method, null, "Maria", "12345678900", null),
        UUID.randomUUID());
  }
}
