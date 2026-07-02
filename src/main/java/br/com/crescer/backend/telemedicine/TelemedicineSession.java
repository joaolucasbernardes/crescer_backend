package br.com.crescer.backend.telemedicine;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import br.com.crescer.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Sala de uma teleconsulta, ligada 1:1 a um agendamento de telemedicina. Guarda a máquina de
 * estados que segura o responsável na tela de espera até o médico entrar (claude.md §8): a sala
 * nasce {@code WAITING} e só o médico anfitrião a leva a {@code LIVE}. As transições falham fechado
 * (P-07). Isolada por clínica (P-06).
 */
@Entity
@Table(name = "telemedicine_session")
public class TelemedicineSession extends TenantScopedEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "appointment_id", nullable = false, updatable = false, unique = true)
  private Appointment appointment;

  // Identificador opaco e aleatório da sala no provedor de mídia — não adivinhável (P-06).
  @Column(name = "room_name", nullable = false, unique = true, length = 64, updatable = false)
  private String roomName;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 16)
  private TelemedicineStatus status;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "host_user_id")
  private User host;

  @Column(name = "started_at")
  private Instant startedAt;

  @Column(name = "doctor_joined_at")
  private Instant doctorJoinedAt;

  @Column(name = "guardian_joined_at")
  private Instant guardianJoinedAt;

  @Column(name = "ended_at")
  private Instant endedAt;

  @Column(name = "guardian_consent_version", length = 40)
  private String guardianConsentVersion;

  @Column(name = "guardian_consent_at")
  private Instant guardianConsentAt;

  protected TelemedicineSession() {
    // exigido pelo JPA
  }

  public TelemedicineSession(Clinic clinic, Appointment appointment, String roomName) {
    super(clinic);
    this.appointment = appointment;
    this.roomName = roomName;
    this.status = TelemedicineStatus.WAITING;
  }

  /**
   * O médico entra e abre a sala. Primeira entrada leva {@code WAITING → LIVE} e marca o anfitrião
   * e o início; reentradas do médico são idempotentes. Sessão encerrada/cancelada não reabre.
   */
  public void start(User doctor, Instant now) {
    requireActive();
    if (status == TelemedicineStatus.WAITING) {
      this.status = TelemedicineStatus.LIVE;
      this.host = doctor;
      this.startedAt = now;
    }
    this.doctorJoinedAt = now;
  }

  /**
   * O responsável entra — só é permitido depois que o médico abriu a sala (status {@code LIVE}).
   */
  public void guardianJoins(Instant now) {
    if (status != TelemedicineStatus.LIVE) {
      throw new IllegalStateException("A teleconsulta ainda não foi iniciada pelo médico.");
    }
    this.guardianJoinedAt = now;
  }

  /** Registra o consentimento (TCLE) do responsável na primeira entrada (LGPD/§8). */
  public void recordConsent(String termVersion, Instant now) {
    if (guardianConsentAt == null) {
      this.guardianConsentVersion = termVersion;
      this.guardianConsentAt = now;
    }
  }

  /** Encerra a sala. Só faz sentido enquanto ativa (agendada ou ao vivo). */
  public void end(Instant now) {
    requireActive();
    this.status = TelemedicineStatus.ENDED;
    this.endedAt = now;
  }

  /** Cancela a sala (ex.: agendamento cancelado) enquanto ainda ativa. */
  public void cancel() {
    requireActive();
    this.status = TelemedicineStatus.CANCELLED;
  }

  private void requireActive() {
    if (status == TelemedicineStatus.ENDED || status == TelemedicineStatus.CANCELLED) {
      throw new IllegalStateException("Teleconsulta encerrada não pode mudar.");
    }
  }

  public Appointment getAppointment() {
    return appointment;
  }

  public String getRoomName() {
    return roomName;
  }

  public TelemedicineStatus getStatus() {
    return status;
  }

  public User getHost() {
    return host;
  }

  public Instant getStartedAt() {
    return startedAt;
  }

  public Instant getDoctorJoinedAt() {
    return doctorJoinedAt;
  }

  public Instant getGuardianJoinedAt() {
    return guardianJoinedAt;
  }

  public Instant getEndedAt() {
    return endedAt;
  }

  public String getGuardianConsentVersion() {
    return guardianConsentVersion;
  }

  public Instant getGuardianConsentAt() {
    return guardianConsentAt;
  }
}
