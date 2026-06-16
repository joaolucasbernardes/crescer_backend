package br.com.crescer.backend.evolution;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import br.com.crescer.backend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Adendo a uma evolução assinada: a forma de corrigir/complementar um registro imutável (RN-02).
 * Datado (via {@code created_at}) e atribuído ao médico autor. Isolado por clínica (P-06).
 */
@Entity
@Table(name = "evolution_addendum")
public class EvolutionAddendum extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "evolution_id", nullable = false, updatable = false)
  private Evolution evolution;

  @Column(nullable = false, columnDefinition = "text")
  private String content;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "authored_by", nullable = false, updatable = false)
  private User authoredBy;

  protected EvolutionAddendum() {
    // exigido pelo JPA
  }

  public EvolutionAddendum(Clinic clinic, Evolution evolution, String content, User authoredBy) {
    super(clinic);
    this.evolution = evolution;
    this.content = content;
    this.authoredBy = authoredBy;
  }

  public Evolution getEvolution() {
    return evolution;
  }

  public String getContent() {
    return content;
  }

  public User getAuthoredBy() {
    return authoredBy;
  }
}
