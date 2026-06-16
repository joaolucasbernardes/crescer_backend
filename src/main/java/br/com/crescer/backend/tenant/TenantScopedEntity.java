package br.com.crescer.backend.tenant;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.common.domain.BaseEntity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.Filter;

/**
 * Base de toda entidade clínica que pertence a uma clínica (P-06). O {@link Filter} aplica {@code
 * clinic_id = :clinicId} automaticamente em toda consulta quando o filtro está habilitado —
 * isolamento por padrão, prevenindo IDOR sem depender de cada query lembrar de filtrar.
 */
@MappedSuperclass
@Filter(name = TenantContext.FILTER_NAME, condition = "clinic_id = :clinicId")
public abstract class TenantScopedEntity extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "clinic_id", nullable = false, updatable = false)
  private Clinic clinic;

  protected TenantScopedEntity() {
    // exigido pelo JPA
  }

  protected TenantScopedEntity(Clinic clinic) {
    this.clinic = clinic;
  }

  public Clinic getClinic() {
    return clinic;
  }

  protected void setClinic(Clinic clinic) {
    this.clinic = clinic;
  }
}
