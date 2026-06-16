package br.com.crescer.backend.patient;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Paciente pediátrico. Estende {@link TenantScopedEntity}: já nasce isolado por clínica (P-06) —
 * toda consulta é filtrada automaticamente pelo {@code clinic_id} do tenant atual.
 */
@Entity
@Table(name = "patient")
public class Patient extends TenantScopedEntity {

  @Column(name = "full_name", nullable = false, length = 160)
  private String fullName;

  @Column(name = "birth_date", nullable = false)
  private LocalDate birthDate;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private BiologicalSex sex;

  protected Patient() {
    // exigido pelo JPA
  }

  public Patient(Clinic clinic, String fullName, LocalDate birthDate, BiologicalSex sex) {
    super(clinic);
    this.fullName = fullName;
    this.birthDate = birthDate;
    this.sex = sex;
  }

  public String getFullName() {
    return fullName;
  }

  public void setFullName(String fullName) {
    this.fullName = fullName;
  }

  public LocalDate getBirthDate() {
    return birthDate;
  }

  public void setBirthDate(LocalDate birthDate) {
    this.birthDate = birthDate;
  }

  public BiologicalSex getSex() {
    return sex;
  }

  public void setSex(BiologicalSex sex) {
    this.sex = sex;
  }
}
