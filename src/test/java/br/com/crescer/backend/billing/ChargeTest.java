package br.com.crescer.backend.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * Invariantes da conta a receber vivem na entidade (P-05): paga é imutável (só se estorna), e as
 * transições recusam estados inválidos ("falhar fechado").
 */
class ChargeTest {

  private static final Instant PAID_AT = Instant.parse("2026-07-08T12:00:00Z");

  private Charge pendingCharge() {
    Clinic clinic = new Clinic("Clínica");
    Patient patient = new Patient(clinic, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE);
    return new Charge(
        clinic, patient, null, null, "Consulta", new BigDecimal("150.00"), null, null);
  }

  @Test
  void startsPending() {
    assertThat(pendingCharge().getStatus()).isEqualTo(ChargeStatus.PENDING);
  }

  @Test
  void registeringPaymentMarksItPaid() {
    Charge charge = pendingCharge();

    charge.registerPayment(PaymentMethod.PIX, PAID_AT, "Maria", "12345678900", null);

    assertThat(charge.getStatus()).isEqualTo(ChargeStatus.PAID);
    assertThat(charge.getPaymentMethod()).isEqualTo(PaymentMethod.PIX);
    assertThat(charge.getPaidAt()).isEqualTo(PAID_AT);
    assertThat(charge.getPayerName()).isEqualTo("Maria");
    assertThat(charge.getPayerDocument()).isEqualTo("12345678900");
    // Parcelas só valem para cartão de crédito.
    assertThat(charge.getInstallments()).isNull();
  }

  @Test
  void creditCardPaymentKeepsInstallments() {
    Charge charge = pendingCharge();

    charge.registerPayment(PaymentMethod.CREDIT_CARD, PAID_AT, "Maria", null, 3);

    assertThat(charge.getInstallments()).isEqualTo(3);
  }

  @Test
  void creditCardWithoutInstallmentsIsSinglePayment() {
    Charge charge = pendingCharge();

    charge.registerPayment(PaymentMethod.CREDIT_CARD, PAID_AT, "Maria", null, null);

    assertThat(charge.getInstallments()).isEqualTo(1);
  }

  @Test
  void paidChargeCannotBePaidAgain() {
    Charge charge = pendingCharge();
    charge.registerPayment(PaymentMethod.PIX, PAID_AT, "Maria", null, null);

    assertThatThrownBy(
            () -> charge.registerPayment(PaymentMethod.CASH, PAID_AT, "Maria", null, null))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void pendingChargeCanBeCancelled() {
    Charge charge = pendingCharge();

    charge.cancel();

    assertThat(charge.getStatus()).isEqualTo(ChargeStatus.CANCELLED);
  }

  @Test
  void paidChargeIsReversedNotCancelled() {
    Charge charge = pendingCharge();
    charge.registerPayment(PaymentMethod.PIX, PAID_AT, "Maria", null, null);

    assertThatThrownBy(charge::cancel).isInstanceOf(IllegalStateException.class);

    charge.reverse();
    assertThat(charge.getStatus()).isEqualTo(ChargeStatus.CANCELLED);
  }

  @Test
  void pendingChargeCannotBeReversed() {
    assertThatThrownBy(() -> pendingCharge().reverse()).isInstanceOf(IllegalStateException.class);
  }
}
