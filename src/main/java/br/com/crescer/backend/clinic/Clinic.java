package br.com.crescer.backend.clinic;

import br.com.crescer.backend.common.domain.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Consultório/clínica. É o tenant que isola os dados (P-06). */
@Entity
@Table(name = "clinic")
public class Clinic extends BaseEntity {

  @Column(nullable = false, length = 160)
  private String name;

  protected Clinic() {
    // exigido pelo JPA
  }

  public Clinic(String name) {
    this.name = name;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }
}
