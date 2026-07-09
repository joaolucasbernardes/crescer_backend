package br.com.crescer.backend.doctor;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import br.com.crescer.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/**
 * Vínculo entre uma criança e um médico responsável por ela. Um paciente pode ter mais de um médico
 * (ex.: ortopedista + neuropediatra) e só é atendido/agendado por quem está vinculado. Isolado por
 * clínica (P-06); um médico só se vincula uma vez a cada criança.
 */
@Entity
@Table(
    name = "patient_doctor_link",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uq_patient_doctor",
            columnNames = {"patient_id", "doctor_id"}))
public class PatientDoctorLink extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "doctor_id", nullable = false, updatable = false)
  private User doctor;

  @Column(name = "assigned_at", nullable = false)
  private Instant assignedAt;

  // Quem criou o vínculo (auditoria); pode ser admin, secretária ou médico.
  @Column(name = "assigned_by")
  private UUID assignedBy;

  protected PatientDoctorLink() {
    // exigido pelo JPA
  }

  public PatientDoctorLink(
      Clinic clinic, Patient patient, User doctor, Instant assignedAt, UUID assignedBy) {
    super(clinic);
    this.patient = patient;
    this.doctor = doctor;
    this.assignedAt = assignedAt;
    this.assignedBy = assignedBy;
  }

  public Patient getPatient() {
    return patient;
  }

  public User getDoctor() {
    return doctor;
  }

  public Instant getAssignedAt() {
    return assignedAt;
  }

  public UUID getAssignedBy() {
    return assignedBy;
  }
}
