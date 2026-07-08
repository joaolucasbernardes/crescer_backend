package br.com.crescer.backend.billing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Contador de recibos por clínica. Uma linha por clínica; o próximo número é obtido sob trava
 * pessimista na transação do pagamento, garantindo sequência sem colisão (P-06).
 */
@Entity
@Table(name = "receipt_counter")
public class ReceiptCounter {

  @Id
  @Column(name = "clinic_id", nullable = false, updatable = false)
  private UUID clinicId;

  @Column(name = "last_number", nullable = false)
  private long lastNumber;

  protected ReceiptCounter() {
    // exigido pelo JPA
  }

  public ReceiptCounter(UUID clinicId) {
    this.clinicId = clinicId;
    this.lastNumber = 0;
  }

  /** Avança para o próximo número e o devolve. */
  public long next() {
    this.lastNumber += 1;
    return this.lastNumber;
  }

  public UUID getClinicId() {
    return clinicId;
  }

  public long getLastNumber() {
    return lastNumber;
  }
}
