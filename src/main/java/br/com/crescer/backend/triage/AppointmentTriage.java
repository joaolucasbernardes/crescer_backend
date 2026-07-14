package br.com.crescer.backend.triage;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Triagem pré-consulta preenchida pelo responsável (RN-15): motivo e um questionário curto que
 * chegam ao médico antes do atendimento. Uma por agendamento; o responsável pode revisá-la até o
 * horário da consulta.
 */
@Entity
@Table(name = "appointment_triage")
public class AppointmentTriage extends TenantScopedEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "appointment_id", nullable = false, updatable = false, unique = true)
  private Appointment appointment;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "guardian_id", nullable = false)
  private Guardian guardian;

  @Column(name = "main_complaint", nullable = false, length = 300)
  private String mainComplaint;

  @Column(length = 500)
  private String symptoms;

  @Column(name = "started_days_ago")
  private Integer startedDaysAgo;

  @Column(length = 300)
  private String medications;

  @Column(length = 500)
  private String questions;

  protected AppointmentTriage() {
    // exigido pelo JPA
  }

  public AppointmentTriage(
      Appointment appointment,
      Guardian guardian,
      String mainComplaint,
      String symptoms,
      Integer startedDaysAgo,
      String medications,
      String questions) {
    // A clínica vem da consulta: o token do responsável não carrega clínica de propósito.
    super(appointment.getClinic());
    this.appointment = appointment;
    apply(guardian, mainComplaint, symptoms, startedDaysAgo, medications, questions);
  }

  /** O responsável pode revisar o preparo até a consulta; a última versão vale. */
  public void update(
      Guardian guardian,
      String mainComplaint,
      String symptoms,
      Integer startedDaysAgo,
      String medications,
      String questions) {
    apply(guardian, mainComplaint, symptoms, startedDaysAgo, medications, questions);
  }

  private void apply(
      Guardian guardian,
      String mainComplaint,
      String symptoms,
      Integer startedDaysAgo,
      String medications,
      String questions) {
    this.guardian = guardian;
    this.mainComplaint = mainComplaint;
    this.symptoms = symptoms;
    this.startedDaysAgo = startedDaysAgo;
    this.medications = medications;
    this.questions = questions;
  }

  public Appointment getAppointment() {
    return appointment;
  }

  public Guardian getGuardian() {
    return guardian;
  }

  public String getMainComplaint() {
    return mainComplaint;
  }

  public String getSymptoms() {
    return symptoms;
  }

  public Integer getStartedDaysAgo() {
    return startedDaysAgo;
  }

  public String getMedications() {
    return medications;
  }

  public String getQuestions() {
    return questions;
  }
}
