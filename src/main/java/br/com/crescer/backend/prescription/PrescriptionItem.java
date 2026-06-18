package br.com.crescer.backend.prescription;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Item de uma prescrição: o medicamento e como administrá-lo. Isolado por clínica (P-06). */
@Entity
@Table(name = "prescription_item")
public class PrescriptionItem extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "prescription_id", nullable = false)
  private Prescription prescription;

  @Column(name = "medication_name", nullable = false, length = 160)
  private String medicationName;

  @Column(nullable = false, length = 120)
  private String dosage;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private MedicationRoute route;

  @Column(nullable = false, length = 120)
  private String frequency;

  @Column(name = "duration_days")
  private Integer durationDays;

  @Column(length = 500)
  private String instructions;

  protected PrescriptionItem() {
    // exigido pelo JPA
  }

  public PrescriptionItem(
      Clinic clinic,
      String medicationName,
      String dosage,
      MedicationRoute route,
      String frequency,
      Integer durationDays,
      String instructions) {
    super(clinic);
    this.medicationName = medicationName;
    this.dosage = dosage;
    this.route = route;
    this.frequency = frequency;
    this.durationDays = durationDays;
    this.instructions = instructions;
  }

  void setPrescription(Prescription prescription) {
    this.prescription = prescription;
  }

  public Prescription getPrescription() {
    return prescription;
  }

  public String getMedicationName() {
    return medicationName;
  }

  public String getDosage() {
    return dosage;
  }

  public MedicationRoute getRoute() {
    return route;
  }

  public String getFrequency() {
    return frequency;
  }

  public Integer getDurationDays() {
    return durationDays;
  }

  public String getInstructions() {
    return instructions;
  }
}
