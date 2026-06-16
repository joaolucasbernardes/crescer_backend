package br.com.crescer.backend.consultation;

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
import java.time.Instant;

/**
 * Consulta (encontro clínico) de uma criança. Estende {@link TenantScopedEntity}: isolada por
 * clínica (P-06). É o nó da linha do tempo do prontuário ao qual as evoluções se prendem.
 */
@Entity
@Table(name = "consultation")
public class Consultation extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private ConsultationType type;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  @Column(name = "chief_complaint", length = 500)
  private String chiefComplaint;

  protected Consultation() {
    // exigido pelo JPA
  }

  public Consultation(
      Clinic clinic,
      Patient patient,
      ConsultationType type,
      Instant occurredAt,
      String chiefComplaint) {
    super(clinic);
    this.patient = patient;
    this.type = type;
    this.occurredAt = occurredAt;
    this.chiefComplaint = chiefComplaint;
  }

  public Patient getPatient() {
    return patient;
  }

  public ConsultationType getType() {
    return type;
  }

  public void setType(ConsultationType type) {
    this.type = type;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public void setOccurredAt(Instant occurredAt) {
    this.occurredAt = occurredAt;
  }

  public String getChiefComplaint() {
    return chiefComplaint;
  }

  public void setChiefComplaint(String chiefComplaint) {
    this.chiefComplaint = chiefComplaint;
  }
}
