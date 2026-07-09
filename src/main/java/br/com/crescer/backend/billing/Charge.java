package br.com.crescer.backend.billing;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Conta a receber de um atendimento. Nasce PENDENTE (ao concluir a consulta ou por lançamento
 * manual) e, ao registrar o pagamento, vira PAGA — quando o recibo é emitido. Isolada por clínica
 * (P-06). Cobrança paga é imutável: a correção é um estorno (RN-05/P-05), que a leva a CANCELADA e
 * anula o recibo. O valor (snapshot do serviço no momento da cobrança) não muda se a tabela de
 * preços for editada depois.
 */
@Entity
@Table(name = "charge")
public class Charge extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  // Agendamento de origem. Nulo em lançamentos manuais (encaixes sem agenda).
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "appointment_id", updatable = false)
  private Appointment appointment;

  // Tipo de atendimento de referência; o valor/descrição já ficam em snapshot nesta cobrança.
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "service_type_id")
  private ServiceType serviceType;

  @Column(nullable = false, length = 200)
  private String description;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private ChargeStatus status;

  @Enumerated(EnumType.STRING)
  @Column(name = "payment_method", length = 20)
  private PaymentMethod paymentMethod;

  @Column(name = "paid_at")
  private Instant paidAt;

  // Parcelas no cartão de crédito (1 = à vista, 2..12 = parcelado). Nulo nas demais formas.
  private Integer installments;

  @Column(name = "payer_name", length = 160)
  private String payerName;

  @Column(name = "payer_document", length = 20)
  private String payerDocument;

  @Column(length = 300)
  private String notes;

  @Column(name = "created_by")
  private UUID createdBy;

  protected Charge() {
    // exigido pelo JPA
  }

  public Charge(
      Clinic clinic,
      Patient patient,
      Appointment appointment,
      ServiceType serviceType,
      String description,
      BigDecimal amount,
      String notes,
      UUID createdBy) {
    super(clinic);
    this.patient = patient;
    this.appointment = appointment;
    this.serviceType = serviceType;
    this.description = description;
    this.amount = amount;
    this.notes = notes;
    this.createdBy = createdBy;
    this.status = ChargeStatus.PENDING;
  }

  /** Registra o recebimento e passa a cobrança para PAGA. Só vale para cobrança pendente. */
  // Zerar as parcelas fora do cartão de crédito é intencional (nulo = sem parcelamento).
  @SuppressWarnings("PMD.NullAssignment")
  public void registerPayment(
      PaymentMethod method,
      Instant paidAt,
      String payerName,
      String payerDocument,
      Integer installments) {
    if (status != ChargeStatus.PENDING) {
      throw new IllegalStateException("Só é possível pagar uma cobrança pendente.");
    }
    this.paymentMethod = method;
    this.paidAt = paidAt;
    this.payerName = payerName;
    this.payerDocument = payerDocument;
    // Parcelas só fazem sentido no cartão de crédito; à vista (ou outra forma) fica nulo.
    this.installments =
        method == PaymentMethod.CREDIT_CARD ? normalizeInstallments(installments) : null;
    this.status = ChargeStatus.PAID;
  }

  private static Integer normalizeInstallments(Integer installments) {
    if (installments == null || installments < 1) {
      return 1;
    }
    return Math.min(installments, 12);
  }

  /** Cancela uma cobrança ainda pendente (nunca uma paga — essa se estorna). */
  public void cancel() {
    if (status != ChargeStatus.PENDING) {
      throw new IllegalStateException("Só é possível cancelar uma cobrança pendente.");
    }
    this.status = ChargeStatus.CANCELLED;
  }

  /**
   * Estorna uma cobrança paga (ação de ADMIN); mantém o histórico do pagamento e anula o recibo.
   */
  public void reverse() {
    if (status != ChargeStatus.PAID) {
      throw new IllegalStateException("Só é possível estornar uma cobrança paga.");
    }
    this.status = ChargeStatus.CANCELLED;
  }

  public Patient getPatient() {
    return patient;
  }

  public Appointment getAppointment() {
    return appointment;
  }

  public ServiceType getServiceType() {
    return serviceType;
  }

  public String getDescription() {
    return description;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public ChargeStatus getStatus() {
    return status;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public Instant getPaidAt() {
    return paidAt;
  }

  public Integer getInstallments() {
    return installments;
  }

  public String getPayerName() {
    return payerName;
  }

  public String getPayerDocument() {
    return payerDocument;
  }

  public String getNotes() {
    return notes;
  }

  public UUID getCreatedBy() {
    return createdBy;
  }
}
