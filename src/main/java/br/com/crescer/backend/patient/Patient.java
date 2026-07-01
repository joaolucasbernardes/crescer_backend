package br.com.crescer.backend.patient;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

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

  // Soft delete: quando preenchido, o paciente está arquivado e some das listagens do dia a dia,
  // mas o prontuário permanece retido (guarda legal obrigatória — CFM/LGPD).
  @Column(name = "archived_at")
  private Instant archivedAt;

  @Column(name = "archived_by")
  private UUID archivedBy;

  @Column(name = "archived_reason", length = 500)
  private String archivedReason;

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

  public boolean isArchived() {
    return archivedAt != null;
  }

  public Instant getArchivedAt() {
    return archivedAt;
  }

  public UUID getArchivedBy() {
    return archivedBy;
  }

  public String getArchivedReason() {
    return archivedReason;
  }

  /**
   * Arquiva o paciente, registrando quem e por quê. Não destrói o prontuário (P-05, guarda legal).
   */
  public void archive(UUID actorId, String reason) {
    this.archivedAt = Instant.now();
    this.archivedBy = actorId;
    this.archivedReason = reason;
  }

  /**
   * Reativa um paciente arquivado, voltando à operação do dia a dia. Limpar os campos para {@code
   * null} é intencional: ausência de {@code archived_at} é justamente o marcador de "ativo" no soft
   * delete (as consultas do dia a dia filtram por {@code archived_at IS NULL}).
   */
  @SuppressWarnings("PMD.NullAssignment")
  public void restore() {
    this.archivedAt = null;
    this.archivedBy = null;
    this.archivedReason = null;
  }
}
