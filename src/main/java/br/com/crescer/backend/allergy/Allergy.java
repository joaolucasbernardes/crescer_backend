package br.com.crescer.backend.allergy;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Alergia registrada de uma criança. Sempre visível e considerada ao prescrever (RN-12/13). Isolada
 * por clínica (P-06).
 */
@Entity
@Table(name = "allergy")
public class Allergy extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Column(nullable = false, length = 160)
  private String substance;

  @Column(length = 500)
  private String reaction;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AllergySeverity severity;

  @Column(name = "recorded_on", nullable = false)
  private LocalDate recordedOn;

  protected Allergy() {
    // exigido pelo JPA
  }

  public Allergy(
      Clinic clinic,
      Patient patient,
      String substance,
      String reaction,
      AllergySeverity severity,
      LocalDate recordedOn) {
    super(clinic);
    this.patient = patient;
    this.substance = substance;
    this.reaction = reaction;
    this.severity = severity;
    this.recordedOn = recordedOn;
  }

  public Patient getPatient() {
    return patient;
  }

  public String getSubstance() {
    return substance;
  }

  public String getReaction() {
    return reaction;
  }

  public AllergySeverity getSeverity() {
    return severity;
  }

  public LocalDate getRecordedOn() {
    return recordedOn;
  }
}
