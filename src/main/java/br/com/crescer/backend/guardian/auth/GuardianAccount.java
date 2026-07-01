package br.com.crescer.backend.guardian.auth;

import br.com.crescer.backend.common.domain.BaseEntity;
import br.com.crescer.backend.guardian.Guardian;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Credencial de acesso do responsável ao app da família. É uma conta separada do {@code app_user}
 * (perfis clínicos): o responsável autentica por vínculo (RN-14), sem o MFA exigido de perfil
 * clínico. Não é escopada por clínica no login — o e-mail é a identidade global — mas o {@link
 * Guardian} associado carrega a clínica, base da autorização por vínculo (P-06).
 */
@Entity
@Table(
    name = "guardian_account",
    uniqueConstraints = {
      @UniqueConstraint(name = "uq_guardian_account_email", columnNames = "email"),
      @UniqueConstraint(name = "uq_guardian_account_guardian", columnNames = "guardian_id")
    })
public class GuardianAccount extends BaseEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "guardian_id", nullable = false, updatable = false)
  private Guardian guardian;

  @Column(nullable = false, length = 255)
  private String email;

  @Column(name = "password_hash", nullable = false, length = 255)
  private String passwordHash;

  @Column(nullable = false)
  private boolean enabled = true;

  protected GuardianAccount() {
    // exigido pelo JPA
  }

  public GuardianAccount(Guardian guardian, String email, String passwordHash) {
    this.guardian = guardian;
    this.email = email;
    this.passwordHash = passwordHash;
  }

  public Guardian getGuardian() {
    return guardian;
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public void setPasswordHash(String passwordHash) {
    this.passwordHash = passwordHash;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }
}
