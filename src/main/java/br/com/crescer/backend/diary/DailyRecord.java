package br.com.crescer.backend.diary;

import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import br.com.crescer.backend.user.User;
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

/**
 * Registro do diário feito em casa pelo responsável (RN-15). Entra no prontuário como "informado
 * pelo responsável" e é imutável como todo relato clínico — o médico não o edita, apenas o carimba
 * como revisado.
 */
@Entity
@Table(name = "daily_record")
public class DailyRecord extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "guardian_id", nullable = false, updatable = false)
  private Guardian guardian;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20, updatable = false)
  private DailyRecordType type;

  @Column(precision = 6, scale = 2, updatable = false)
  private BigDecimal value;

  @Column(length = 500, updatable = false)
  private String note;

  @Column(name = "recorded_at", nullable = false, updatable = false)
  private Instant recordedAt;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reviewed_by")
  private User reviewedBy;

  protected DailyRecord() {
    // exigido pelo JPA
  }

  public DailyRecord(
      Patient patient,
      Guardian guardian,
      DailyRecordType type,
      BigDecimal value,
      String note,
      Instant recordedAt) {
    // A clínica vem da criança: o token do responsável não carrega clínica de propósito.
    super(patient.getClinic());
    this.patient = patient;
    this.guardian = guardian;
    this.type = type;
    this.value = value;
    this.note = note;
    this.recordedAt = recordedAt;
  }

  /** Carimbo de revisão do médico (RN-15). Idempotente: a primeira revisão prevalece. */
  public void review(User doctor) {
    if (reviewedAt == null) {
      this.reviewedAt = Instant.now();
      this.reviewedBy = doctor;
    }
  }

  public Patient getPatient() {
    return patient;
  }

  public Guardian getGuardian() {
    return guardian;
  }

  public DailyRecordType getType() {
    return type;
  }

  public BigDecimal getValue() {
    return value;
  }

  public String getNote() {
    return note;
  }

  public Instant getRecordedAt() {
    return recordedAt;
  }

  public Instant getReviewedAt() {
    return reviewedAt;
  }

  public User getReviewedBy() {
    return reviewedBy;
  }
}
