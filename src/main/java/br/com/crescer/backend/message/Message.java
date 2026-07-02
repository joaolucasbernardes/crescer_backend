package br.com.crescer.backend.message;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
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

/**
 * Mensagem segura vinculada ao prontuário de uma criança (RN-16). O diálogo é de mão dupla: o autor
 * é um usuário da equipe ({@link #author}) OU o responsável pelo app da família ({@link
 * #guardianAuthor}), nunca os dois — o {@link #senderKind} diz qual. Isolada por clínica (P-06); no
 * fluxo do responsável a clínica é a da própria criança, já que o token dele não carrega tenant.
 */
@Entity
@Table(name = "message")
public class Message extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Enumerated(EnumType.STRING)
  @Column(name = "sender_kind", nullable = false, length = 16)
  private SenderKind senderKind;

  // Autor da equipe (perfil clínico). Nulo quando a mensagem vem do responsável.
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "author_id", updatable = false)
  private User author;

  // Autor responsável (app da família). Nulo quando a mensagem vem da equipe.
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "guardian_author_id", updatable = false)
  private Guardian guardianAuthor;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  @Column(name = "read_by_clinic_at")
  private Instant readByClinicAt;

  @Column(name = "read_by_guardian_at")
  private Instant readByGuardianAt;

  protected Message() {
    // exigido pelo JPA
  }

  /** Mensagem escrita pela equipe da clínica para o prontuário da criança. */
  public Message(Clinic clinic, Patient patient, User author, String content) {
    super(clinic);
    this.patient = patient;
    this.author = author;
    this.senderKind = SenderKind.CLINIC;
    this.content = content;
  }

  /** Mensagem escrita pelo responsável no app da família; herda a clínica da própria criança. */
  public Message(Patient patient, Guardian guardianAuthor, String content) {
    super(patient.getClinic());
    this.patient = patient;
    this.guardianAuthor = guardianAuthor;
    this.senderKind = SenderKind.GUARDIAN;
    this.content = content;
  }

  public Patient getPatient() {
    return patient;
  }

  public SenderKind getSenderKind() {
    return senderKind;
  }

  public User getAuthor() {
    return author;
  }

  public Guardian getGuardianAuthor() {
    return guardianAuthor;
  }

  public String getContent() {
    return content;
  }

  public Instant getReadByClinicAt() {
    return readByClinicAt;
  }

  public Instant getReadByGuardianAt() {
    return readByGuardianAt;
  }
}
