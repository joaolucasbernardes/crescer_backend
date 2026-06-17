package br.com.crescer.backend.message;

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

/** Mensagem segura vinculada ao prontuário de uma criança (RN-16). Isolada por clínica (P-06). */
@Entity
@Table(name = "message")
public class Message extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "author_id", nullable = false, updatable = false)
  private User author;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  protected Message() {
    // exigido pelo JPA
  }

  public Message(Clinic clinic, Patient patient, User author, String content) {
    super(clinic);
    this.patient = patient;
    this.author = author;
    this.content = content;
  }

  public Patient getPatient() {
    return patient;
  }

  public User getAuthor() {
    return author;
  }

  public String getContent() {
    return content;
  }
}
