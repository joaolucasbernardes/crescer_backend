package br.com.crescer.backend.push;

import br.com.crescer.backend.common.domain.BaseEntity;
import br.com.crescer.backend.guardian.Guardian;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Inscrição de Web Push de um dispositivo do responsável. O endpoint é a URL única que o serviço de
 * push do navegador gerou para este dispositivo; p256dh/auth são as chaves do navegador que cifram
 * o conteúdo de ponta a ponta (RFC 8291). Não é escopada por clínica: o dado pertence ao
 * responsável, como a conta de acesso dele.
 */
@Entity
@Table(name = "push_subscription")
public class PushSubscription extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "guardian_id", nullable = false)
  private Guardian guardian;

  @Column(nullable = false, length = 2048, updatable = false)
  private String endpoint;

  @Column(nullable = false, length = 128)
  private String p256dh;

  @Column(nullable = false, length = 64)
  private String auth;

  protected PushSubscription() {
    // exigido pelo JPA
  }

  public PushSubscription(Guardian guardian, String endpoint, String p256dh, String auth) {
    this.guardian = guardian;
    this.endpoint = endpoint;
    this.p256dh = p256dh;
    this.auth = auth;
  }

  /**
   * Reaproveita a inscrição quando o mesmo navegador se inscreve de novo (o endpoint identifica o
   * dispositivo; o dono e as chaves podem ter mudado — ex.: outra conta no mesmo celular).
   */
  public void renew(Guardian guardian, String p256dh, String auth) {
    this.guardian = guardian;
    this.p256dh = p256dh;
    this.auth = auth;
  }

  public Guardian getGuardian() {
    return guardian;
  }

  public String getEndpoint() {
    return endpoint;
  }

  public String getP256dh() {
    return p256dh;
  }

  public String getAuth() {
    return auth;
  }
}
