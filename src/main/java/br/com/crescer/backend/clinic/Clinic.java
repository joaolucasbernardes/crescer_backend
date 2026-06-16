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

  protected Clinic() {
    // exigido pelo JPA
  }

  public Clinic(String name) {
    this.name = name;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }
}
