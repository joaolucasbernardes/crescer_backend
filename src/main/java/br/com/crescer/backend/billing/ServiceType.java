package br.com.crescer.backend.billing;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Tipo de atendimento com preço (tabela de preços da clínica). Isolado por clínica (P-06). Não se
 * exclui: desativar preserva o histórico das cobranças que o referenciam.
 */
@Entity
@Table(name = "service_type")
public class ServiceType extends TenantScopedEntity {

  @Column(nullable = false, length = 120)
  private String name;

  @Column(length = 300)
  private String description;

  @Column(nullable = false, precision = 12, scale = 2)
  private BigDecimal price;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ServiceTypeKind kind;

  @Column(nullable = false)
  private boolean active = true;

  protected ServiceType() {
    // exigido pelo JPA
  }

  public ServiceType(
      Clinic clinic, String name, String description, BigDecimal price, ServiceTypeKind kind) {
    super(clinic);
    this.name = name;
    this.description = description;
    this.price = price;
    this.kind = kind;
    this.active = true;
  }

  /** Edita nome, descrição, preço e categoria. Cobranças passadas guardam o valor em snapshot. */
  public void update(String name, String description, BigDecimal price, ServiceTypeKind kind) {
    this.name = name;
    this.description = description;
    this.price = price;
    this.kind = kind;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public BigDecimal getPrice() {
    return price;
  }

  public ServiceTypeKind getKind() {
    return kind;
  }

  public boolean isActive() {
    return active;
  }
}
