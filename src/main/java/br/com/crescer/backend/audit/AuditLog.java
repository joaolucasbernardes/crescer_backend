package br.com.crescer.backend.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.UuidGenerator;

/**
 * Entrada imutável do log de auditoria. Sem setters por design (P-05): uma vez gravada, não muda —
 * o banco também bloqueia UPDATE/DELETE por trigger.
 */
@Entity
@Table(name = "audit_log")
public class AuditLog {

  @Id @UuidGenerator private UUID id;

  // Ordem total da cadeia; gerada pelo banco (IDENTITY), apenas lida pela aplicação.
  @Column(insertable = false, updatable = false)
  private Long seq;

  @Column(nullable = false)
  private Instant occurredAt;

  private UUID actorUserId;
  private String actorEmail;
  private UUID clinicId;

  @Column(nullable = false)
  private String action;

  private String httpMethod;
  private String path;
  private Integer statusCode;
  private String ip;

  private String prevHash;

  @Column(nullable = false)
  private String entryHash;

  protected AuditLog() {
    // exigido pelo JPA
  }

  private AuditLog(AuditEntry entry, String prevHash, String entryHash) {
    this.occurredAt = entry.occurredAt();
    this.actorUserId = entry.actorUserId();
    this.actorEmail = entry.actorEmail();
    this.clinicId = entry.clinicId();
    this.action = entry.action();
    this.httpMethod = entry.httpMethod();
    this.path = entry.path();
    this.statusCode = entry.statusCode();
    this.ip = entry.ip();
    this.prevHash = prevHash;
    this.entryHash = entryHash;
  }

  public static AuditLog of(AuditEntry entry, String prevHash, String entryHash) {
    return new AuditLog(entry, prevHash, entryHash);
  }

  public UUID getId() {
    return id;
  }

  public Long getSeq() {
    return seq;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }

  public UUID getActorUserId() {
    return actorUserId;
  }

  public String getActorEmail() {
    return actorEmail;
  }

  public UUID getClinicId() {
    return clinicId;
  }

  public String getAction() {
    return action;
  }

  public String getHttpMethod() {
    return httpMethod;
  }

  public String getPath() {
    return path;
  }

  public Integer getStatusCode() {
    return statusCode;
  }

  public String getIp() {
    return ip;
  }

  public String getPrevHash() {
    return prevHash;
  }

  public String getEntryHash() {
    return entryHash;
  }
}
