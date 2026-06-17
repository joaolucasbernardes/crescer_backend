package br.com.crescer.backend.appointment;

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

/** Agendamento de um paciente na agenda da clínica. Isolado por clínica (P-06). */
@Entity
@Table(name = "appointment")
public class Appointment extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Column(name = "scheduled_at", nullable = false)
  private Instant scheduledAt;

  @Column(length = 300)
  private String reason;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AppointmentStatus status;

  protected Appointment() {
    // exigido pelo JPA
  }

  public Appointment(Clinic clinic, Patient patient, Instant scheduledAt, String reason) {
    super(clinic);
    this.patient = patient;
    this.scheduledAt = scheduledAt;
    this.reason = reason;
    this.status = AppointmentStatus.SCHEDULED;
  }

  /** Confirma o agendamento (ex.: confirmação do responsável). */
  public void confirm() {
    requireActive();
    this.status = AppointmentStatus.CONFIRMED;
  }

  /** Cancela o agendamento. */
  public void cancel() {
    this.status = AppointmentStatus.CANCELLED;
  }

  /** Marca como realizado. */
  public void complete() {
    requireActive();
    this.status = AppointmentStatus.COMPLETED;
  }

  /** Remarca para um novo horário, voltando ao estado agendado. */
  public void rescheduleTo(Instant newScheduledAt) {
    requireActive();
    this.scheduledAt = newScheduledAt;
    this.status = AppointmentStatus.SCHEDULED;
  }

  private void requireActive() {
    if (status == AppointmentStatus.CANCELLED || status == AppointmentStatus.COMPLETED) {
      throw new IllegalStateException("Agendamento encerrado não pode mudar.");
    }
  }

  public Patient getPatient() {
    return patient;
  }

  public Instant getScheduledAt() {
    return scheduledAt;
  }

  public String getReason() {
    return reason;
  }

  public AppointmentStatus getStatus() {
    return status;
  }
}
