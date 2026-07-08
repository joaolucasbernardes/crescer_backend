package br.com.crescer.backend.clinic;

import br.com.crescer.backend.common.domain.BaseEntity;
import br.com.crescer.backend.tenant.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.FilterDef;
import org.hibernate.annotations.ParamDef;

/**
 * Consultório/clínica. É o tenant que isola os dados (P-06). Declara aqui o {@code @FilterDef} do
 * isolamento por clínica, que as entidades clínicas aplicam via {@code @Filter} (ver {@link
 * br.com.crescer.backend.tenant.TenantScopedEntity}).
 */
@Entity
@Table(name = "clinic")
@FilterDef(
    name = TenantContext.FILTER_NAME,
    parameters = @ParamDef(name = TenantContext.PARAM_CLINIC_ID, type = UUID.class))
public class Clinic extends BaseEntity {

  @Column(nullable = false, length = 160)
  private String name;

  // Dados fiscais para o cabeçalho do recibo — opcionais, editados pelo ADMIN.
  @Column(length = 18)
  private String cnpj;

  @Column(length = 300)
  private String address;

  @Column(length = 20)
  private String phone;

  @Column(name = "receipt_issuer_name", length = 160)
  private String receiptIssuerName;

  @Column(name = "receipt_issuer_registration", length = 60)
  private String receiptIssuerRegistration;

  protected Clinic() {
    // exigido pelo JPA
  }

  public Clinic(String name) {
    this.name = name;
  }

  /** Atualiza os dados fiscais usados no recibo. */
  public void updateBillingProfile(
      String cnpj,
      String address,
      String phone,
      String receiptIssuerName,
      String receiptIssuerRegistration) {
    this.cnpj = cnpj;
    this.address = address;
    this.phone = phone;
    this.receiptIssuerName = receiptIssuerName;
    this.receiptIssuerRegistration = receiptIssuerRegistration;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getCnpj() {
    return cnpj;
  }

  public String getAddress() {
    return address;
  }

  public String getPhone() {
    return phone;
  }

  public String getReceiptIssuerName() {
    return receiptIssuerName;
  }

  public String getReceiptIssuerRegistration() {
    return receiptIssuerRegistration;
  }
}
