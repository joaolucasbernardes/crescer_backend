package br.com.crescer.backend.milestone;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/** Marco do desenvolvimento atingido por uma criança. Isolado por clínica (P-06). */
@Entity
@Table(name = "achieved_milestone")
public class AchievedMilestone extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Column(name = "milestone_code", nullable = false, length = 40)
  private String milestoneCode;

  @Column(name = "achieved_on", nullable = false)
  private LocalDate achievedOn;

  protected AchievedMilestone() {
    // exigido pelo JPA
  }

  public AchievedMilestone(
      Clinic clinic, Patient patient, String milestoneCode, LocalDate achievedOn) {
    super(clinic);
    this.patient = patient;
    this.milestoneCode = milestoneCode;
    this.achievedOn = achievedOn;
  }

  public Patient getPatient() {
    return patient;
  }

  public String getMilestoneCode() {
    return milestoneCode;
  }

  public LocalDate getAchievedOn() {
    return achievedOn;
  }
}
