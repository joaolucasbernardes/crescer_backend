package br.com.crescer.backend.guardian;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Responsável legal pela criança. Estende {@link TenantScopedEntity}: isolado por clínica (P-06).
 */
@Entity
@Table(name = "guardian")
public class Guardian extends TenantScopedEntity {

  @Column(name = "full_name", nullable = false, length = 160)
  private String fullName;

  @Column(length = 11)
  private String cpf;

  @Column(length = 255)
  private String email;

  @Column(length = 20)
  private String phone;

  @Embedded private Address address;

  protected Guardian() {
    // exigido pelo JPA
  }

  public Guardian(Clinic clinic, String fullName, String cpf, String email, String phone) {
    super(clinic);
    this.fullName = fullName;
    this.cpf = cpf;
    this.email = email;
    this.phone = phone;
  }

  public String getFullName() {
    return fullName;
  }

  public void setFullName(String fullName) {
    this.fullName = fullName;
  }

  public String getCpf() {
    return cpf;
  }

  public void setCpf(String cpf) {
    this.cpf = cpf;
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getPhone() {
    return phone;
  }

  public void setPhone(String phone) {
    this.phone = phone;
  }

  public Address getAddress() {
    return address;
  }

  public void setAddress(Address address) {
    this.address = address;
  }
}
