package br.com.crescer.backend.attachment;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Metadados de um anexo clínico. O conteúdo do arquivo vive no storage S3-compatível, referenciado
 * por {@code storageKey}; aqui ficam só os dados para listar, auditar e localizar o objeto. Isolado
 * por clínica (P-06).
 */
@Entity
@Table(name = "attachment")
public class Attachment extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Column(name = "file_name", nullable = false, length = 255)
  private String fileName;

  @Column(name = "content_type", nullable = false, length = 120)
  private String contentType;

  @Column(name = "size_bytes", nullable = false)
  private long sizeBytes;

  @Column(name = "storage_key", nullable = false, length = 255, updatable = false)
  private String storageKey;

  @Column(name = "uploaded_by", nullable = false, updatable = false)
  private UUID uploadedBy;

  protected Attachment() {
    // exigido pelo JPA
  }

  public Attachment(
      Clinic clinic,
      Patient patient,
      String fileName,
      String contentType,
      long sizeBytes,
      String storageKey,
      UUID uploadedBy) {
    super(clinic);
    this.patient = patient;
    this.fileName = fileName;
    this.contentType = contentType;
    this.sizeBytes = sizeBytes;
    this.storageKey = storageKey;
    this.uploadedBy = uploadedBy;
  }

  public Patient getPatient() {
    return patient;
  }

  public String getFileName() {
    return fileName;
  }

  public String getContentType() {
    return contentType;
  }

  public long getSizeBytes() {
    return sizeBytes;
  }

  public String getStorageKey() {
    return storageKey;
  }

  public UUID getUploadedBy() {
    return uploadedBy;
  }
}
