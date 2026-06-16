package br.com.crescer.backend.evolution;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.consultation.Consultation;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import br.com.crescer.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Evolução clínica de uma consulta. Rascunho é editável; ao ser assinada vira imutável (RN-01/02) —
 * a regra é reforçada por trigger no banco. Só o médico assina (RN-03). Isolada por clínica (P-06).
 */
@Entity
@Table(name = "evolution")
public class Evolution extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "consultation_id", nullable = false, updatable = false)
  private Consultation consultation;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  @Column(nullable = false)
  private boolean signed = false;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "signed_by")
  private User signedBy;

  @Column(name = "signed_at")
  private Instant signedAt;

  protected Evolution() {
    // exigido pelo JPA
  }

  public Evolution(Clinic clinic, Consultation consultation, String content) {
    super(clinic);
    this.consultation = consultation;
    this.content = content;
  }

  /** Assina a evolução, fixando autor e instante. A partir daqui não pode mais ser alterada. */
  public void sign(User doctor, Instant when) {
    this.signed = true;
    this.signedBy = doctor;
    this.signedAt = when;
  }

  public Consultation getConsultation() {
    return consultation;
  }

  public String getContent() {
    return content;
  }

  public void setContent(String content) {
    this.content = content;
  }

  public boolean isSigned() {
    return signed;
  }

  public User getSignedBy() {
    return signedBy;
  }

  public Instant getSignedAt() {
    return signedAt;
  }
}
