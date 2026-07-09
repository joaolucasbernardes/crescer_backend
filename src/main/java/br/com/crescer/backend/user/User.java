package br.com.crescer.backend.user;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.common.domain.BaseEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.EnumSet;
import java.util.Set;

/** Usuário do sistema (médico, secretária ou admin), sempre vinculado a uma clínica. */
@Entity
@Table(name = "app_user")
public class User extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "clinic_id", nullable = false)
  private Clinic clinic;

  @Column(nullable = false, length = 160)
  private String name;

  @Column(nullable = false, length = 255)
  private String email;

  @Column(name = "password_hash", nullable = false, length = 255)
  private String passwordHash;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "mfa_secret", length = 64)
  private String mfaSecret;

  @Column(name = "mfa_enabled", nullable = false)
  private boolean mfaEnabled = false;

  @ElementCollection(fetch = FetchType.EAGER)
  @CollectionTable(name = "app_user_role", joinColumns = @JoinColumn(name = "user_id"))
  @Column(name = "role", nullable = false, length = 32)
  @Enumerated(EnumType.STRING)
  private Set<Role> roles = EnumSet.noneOf(Role.class);

  protected User() {
    // exigido pelo JPA
  }

  public User(Clinic clinic, String name, String email, String passwordHash, Set<Role> roles) {
    this.clinic = clinic;
    this.name = name;
    this.email = email;
    this.passwordHash = passwordHash;
    this.roles = copyOf(roles);
  }

  public Clinic getClinic() {
    return clinic;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getEmail() {
    return email;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public void setPasswordHash(String passwordHash) {
    this.passwordHash = passwordHash;
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  public Set<Role> getRoles() {
    return Set.copyOf(roles);
  }

  public void setRoles(Set<Role> roles) {
    this.roles = copyOf(roles);
  }

  private static Set<Role> copyOf(Set<Role> roles) {
    return roles.isEmpty() ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(roles);
  }

  /** Verdadeiro se o usuário tem ao menos um perfil clínico (edita conteúdo clínico). */
  public boolean hasClinicalRole() {
    return roles.stream().anyMatch(Role::isClinical);
  }

  /**
   * Todo usuário interno — médico, secretária ou admin — acessa dado sensível de criança e por isso
   * passa pelo segundo fator no login (RN-19, P-01). Diferente de {@link #hasClinicalRole()}, que
   * marca só quem edita conteúdo clínico.
   */
  public boolean requiresMfa() {
    return !roles.isEmpty();
  }

  public String getMfaSecret() {
    return mfaSecret;
  }

  public void setMfaSecret(String mfaSecret) {
    this.mfaSecret = mfaSecret;
  }

  public boolean isMfaEnabled() {
    return mfaEnabled;
  }

  public void setMfaEnabled(boolean mfaEnabled) {
    this.mfaEnabled = mfaEnabled;
  }
}
