package br.com.crescer.backend.message;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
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

  // Texto da mensagem. Opcional: nulo quando a mensagem é só uma imagem (com ou sem legenda).
  @Column(columnDefinition = "text")
  private String content;

  // Imagem anexa (opcional). O binário vive no storage; aqui ficam só a chave e os metadados.
  @Column(name = "image_storage_key", length = 255, updatable = false)
  private String imageStorageKey;

  @Column(name = "image_content_type", length = 64, updatable = false)
  private String imageContentType;

  @Column(name = "image_size_bytes", updatable = false)
  private Long imageSizeBytes;

  // Sessão de teleconsulta durante a qual a mensagem foi trocada (nula fora de teleconsulta). O
  // backend carimba enquanto a sala está LIVE; serve para a thread sinalizar o trecho da chamada.
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "telemedicine_session_id")
  private TelemedicineSession telemedicineSession;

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

  /** Mensagem da equipe com imagem anexa (legenda opcional em {@code content}). */
  public Message(
      Clinic clinic,
      Patient patient,
      User author,
      String content,
      String imageStorageKey,
      String imageContentType,
      long imageSizeBytes) {
    super(clinic);
    this.patient = patient;
    this.author = author;
    this.senderKind = SenderKind.CLINIC;
    this.content = content;
    this.imageStorageKey = imageStorageKey;
    this.imageContentType = imageContentType;
    this.imageSizeBytes = imageSizeBytes;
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

  public String getImageStorageKey() {
    return imageStorageKey;
  }

  public String getImageContentType() {
    return imageContentType;
  }

  public Long getImageSizeBytes() {
    return imageSizeBytes;
  }

  /** Se a mensagem carrega uma imagem (o front decide entre mostrar texto e/ou miniatura). */
  public boolean hasImage() {
    return imageStorageKey != null;
  }

  public TelemedicineSession getTelemedicineSession() {
    return telemedicineSession;
  }

  /** Marca que esta mensagem foi trocada dentro de uma teleconsulta ao vivo (RN-16/§8). */
  public void attachToSession(TelemedicineSession session) {
    this.telemedicineSession = session;
  }

  public Instant getReadByClinicAt() {
    return readByClinicAt;
  }

  public Instant getReadByGuardianAt() {
    return readByGuardianAt;
  }
}
