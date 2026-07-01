package br.com.crescer.backend.vaccine.catalog;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Vacina cadastrada no catálogo da clínica. O {@code code} casa com o calendário PNI (situação
 * vacinal); o {@code name} e o {@code manufacturer} aceleram o registro de dose. Isolada por
 * clínica (P-06); o código é único dentro da clínica.
 */
@Entity
@Table(
    name = "vaccine_catalog",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uq_vaccine_catalog_code",
            columnNames = {"clinic_id", "code"}))
public class VaccineCatalogEntry extends TenantScopedEntity {

  @Column(nullable = false, length = 40)
  private String code;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(length = 120)
  private String manufacturer;

  protected VaccineCatalogEntry() {
    // exigido pelo JPA
  }

  public VaccineCatalogEntry(Clinic clinic, String code, String name, String manufacturer) {
    super(clinic);
    this.code = code;
    this.name = name;
    this.manufacturer = manufacturer;
  }

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getManufacturer() {
    return manufacturer;
  }

  public void setManufacturer(String manufacturer) {
    this.manufacturer = manufacturer;
  }
}
