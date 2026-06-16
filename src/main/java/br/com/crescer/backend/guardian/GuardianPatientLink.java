package br.com.crescer.backend.guardian;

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
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

/**
 * Vínculo entre um responsável e uma criança, carregando o registro de consentimento LGPD (RN-14):
 * versão do termo aceito e o instante em que o consentimento foi dado. Isolado por clínica (P-06).
 */
@Entity
@Table(
    name = "guardian_patient_link",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uq_guardian_patient",
            columnNames = {"guardian_id", "patient_id"}))
public class GuardianPatientLink extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "guardian_id", nullable = false, updatable = false)
  private Guardian guardian;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private Relationship relationship;

  @Column(name = "consent_term_version", nullable = false, length = 40)
  private String consentTermVersion;

  @Column(name = "consent_granted_at", nullable = false)
  private Instant consentGrantedAt;

  protected GuardianPatientLink() {
    // exigido pelo JPA
  }

  public GuardianPatientLink(
      Clinic clinic,
      Guardian guardian,
      Patient patient,
      Relationship relationship,
      String consentTermVersion,
      Instant consentGrantedAt) {
    super(clinic);
    this.guardian = guardian;
    this.patient = patient;
    this.relationship = relationship;
    this.consentTermVersion = consentTermVersion;
    this.consentGrantedAt = consentGrantedAt;
  }

  public Guardian getGuardian() {
    return guardian;
  }

  public Patient getPatient() {
    return patient;
  }

  public Relationship getRelationship() {
    return relationship;
  }

  public String getConsentTermVersion() {
    return consentTermVersion;
  }

  public Instant getConsentGrantedAt() {
    return consentGrantedAt;
  }
}
