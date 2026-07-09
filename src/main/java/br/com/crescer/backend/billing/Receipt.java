package br.com.crescer.backend.billing;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Recibo fiscal de uma cobrança paga. Numerado sequencialmente por clínica. Os campos são snapshots
 * do momento da emissão (valor, pagador, dados da clínica) — o recibo não muda depois (P-05).
 * Estornar a cobrança anula o recibo ({@code voidedAt}), sem apagá-lo. Isolado por clínica (P-06).
 */
@Entity
@Table(name = "receipt")
public class Receipt extends TenantScopedEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "charge_id", nullable = false, updatable = false)
  private Charge charge;

  @Column(nullable = false, updatable = false)
  private long number;

  @Column(name = "issued_at", nullable = false, updatable = false)
  private Instant issuedAt;

  @Column(nullable = false, precision = 12, scale = 2, updatable = false)
  private BigDecimal amount;

  @Column(nullable = false, length = 200, updatable = false)
  private String description;

  @Column(name = "patient_name", nullable = false, length = 160, updatable = false)
  private String patientName;

  @Column(name = "payer_name", length = 160, updatable = false)
  private String payerName;

  @Column(name = "payer_document", length = 20, updatable = false)
  private String payerDocument;

  @Enumerated(EnumType.STRING)
  @Column(name = "payment_method", length = 20, updatable = false)
  private PaymentMethod paymentMethod;

  // Parcelas no cartão de crédito (1 = à vista). Nulo nas demais formas.
  @Column(updatable = false)
  private Integer installments;

  @Column(name = "clinic_name", nullable = false, length = 160, updatable = false)
  private String clinicName;

  @Column(name = "clinic_cnpj", length = 18, updatable = false)
  private String clinicCnpj;

  @Column(name = "clinic_address", length = 300, updatable = false)
  private String clinicAddress;

  @Column(name = "clinic_phone", length = 20, updatable = false)
  private String clinicPhone;

  @Column(name = "issuer_name", length = 160, updatable = false)
  private String issuerName;

  @Column(name = "issuer_registration", length = 60, updatable = false)
  private String issuerRegistration;

  @Column(name = "issued_by", updatable = false)
  private UUID issuedBy;

  @Column(name = "voided_at")
  private Instant voidedAt;

  protected Receipt() {
    // exigido pelo JPA
  }

  public Receipt(
      Clinic clinic,
      Charge charge,
      long number,
      Instant issuedAt,
      String patientName,
      UUID issuedBy) {
    super(clinic);
    this.charge = charge;
    this.number = number;
    this.issuedAt = issuedAt;
    this.patientName = patientName;
    this.issuedBy = issuedBy;
    // Snapshot da cobrança paga.
    this.amount = charge.getAmount();
    this.description = charge.getDescription();
    this.payerName = charge.getPayerName();
    this.payerDocument = charge.getPayerDocument();
    this.paymentMethod = charge.getPaymentMethod();
    this.installments = charge.getInstallments();
    // Snapshot dos dados fiscais da clínica.
    this.clinicName = clinic.getName();
    this.clinicCnpj = clinic.getCnpj();
    this.clinicAddress = clinic.getAddress();
    this.clinicPhone = clinic.getPhone();
    this.issuerName = clinic.getReceiptIssuerName();
    this.issuerRegistration = clinic.getReceiptIssuerRegistration();
  }

  /** Anula o recibo (estorno da cobrança). Mantém o registro para auditoria. */
  public void voidReceipt(Instant when) {
    this.voidedAt = when;
  }

  public Charge getCharge() {
    return charge;
  }

  public long getNumber() {
    return number;
  }

  public Instant getIssuedAt() {
    return issuedAt;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public String getDescription() {
    return description;
  }

  public String getPatientName() {
    return patientName;
  }

  public String getPayerName() {
    return payerName;
  }

  public String getPayerDocument() {
    return payerDocument;
  }

  public PaymentMethod getPaymentMethod() {
    return paymentMethod;
  }

  public Integer getInstallments() {
    return installments;
  }

  public String getClinicName() {
    return clinicName;
  }

  public String getClinicCnpj() {
    return clinicCnpj;
  }

  public String getClinicAddress() {
    return clinicAddress;
  }

  public String getClinicPhone() {
    return clinicPhone;
  }

  public String getIssuerName() {
    return issuerName;
  }

  public String getIssuerRegistration() {
    return issuerRegistration;
  }

  public UUID getIssuedBy() {
    return issuedBy;
  }

  public Instant getVoidedAt() {
    return voidedAt;
  }
}
