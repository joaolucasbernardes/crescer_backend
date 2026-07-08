package br.com.crescer.backend.appointment;

import br.com.crescer.backend.billing.ServiceType;
import br.com.crescer.backend.clinic.Clinic;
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

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private AppointmentModality modality;

  // Médico responsável pela consulta. Nulo em presencial; obrigatório na telemedicina (anfitrião
  // que inicia a sala). Validado no serviço.
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "professional_id")
  private User professional;

  // Tipo de atendimento (tabela de preços). Opcional: define o valor e gera a cobrança ao concluir.
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "service_type_id")
  private ServiceType serviceType;

  protected Appointment() {
    // exigido pelo JPA
  }

  /** Consulta presencial sem profissional atribuído (retrocompatível). */
  public Appointment(Clinic clinic, Patient patient, Instant scheduledAt, String reason) {
    this(clinic, patient, scheduledAt, reason, AppointmentModality.IN_PERSON, null);
  }

  public Appointment(
      Clinic clinic,
      Patient patient,
      Instant scheduledAt,
      String reason,
      AppointmentModality modality,
      User professional) {
    super(clinic);
    this.patient = patient;
    this.scheduledAt = scheduledAt;
    this.reason = reason;
    this.status = AppointmentStatus.SCHEDULED;
    this.modality = modality;
    this.professional = professional;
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

  public AppointmentModality getModality() {
    return modality;
  }

  public User getProfessional() {
    return professional;
  }

  public ServiceType getServiceType() {
    return serviceType;
  }

  public void setServiceType(ServiceType serviceType) {
    this.serviceType = serviceType;
  }
}
