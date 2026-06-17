package br.com.crescer.backend.vaccine;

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

/**
 * Dose de vacina aplicada numa criança, com a rastreabilidade exigida (lote/fabricante/aplicador —
 * RN-10). Isolada por clínica (P-06).
 */
@Entity
@Table(name = "applied_vaccine")
public class AppliedVaccine extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Column(name = "vaccine_code", nullable = false, length = 40)
  private String vaccineCode;

  @Column(name = "dose_number", nullable = false)
  private int doseNumber;

  @Column(name = "applied_on", nullable = false)
  private LocalDate appliedOn;

  @Column(length = 60)
  private String lot;

  @Column(length = 120)
  private String manufacturer;

  @Column(length = 160)
  private String applicator;

  protected AppliedVaccine() {
    // exigido pelo JPA
  }

  public AppliedVaccine(
      Clinic clinic,
      Patient patient,
      String vaccineCode,
      int doseNumber,
      LocalDate appliedOn,
      String lot,
      String manufacturer,
      String applicator) {
    super(clinic);
    this.patient = patient;
    this.vaccineCode = vaccineCode;
    this.doseNumber = doseNumber;
    this.appliedOn = appliedOn;
    this.lot = lot;
    this.manufacturer = manufacturer;
    this.applicator = applicator;
  }

  public Patient getPatient() {
    return patient;
  }

  public String getVaccineCode() {
    return vaccineCode;
  }

  public int getDoseNumber() {
    return doseNumber;
  }

  public LocalDate getAppliedOn() {
    return appliedOn;
  }

  public String getLot() {
    return lot;
  }

  public String getManufacturer() {
    return manufacturer;
  }

  public String getApplicator() {
    return applicator;
  }
}
