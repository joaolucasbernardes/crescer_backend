package br.com.crescer.backend.prescription;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.tenant.TenantScopedEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Prescrição médica de um paciente: agrupa os itens prescritos e registra o médico responsável
 * (RN-03). É um registro clínico — criado e consultado, não editado. Isolada por clínica (P-06).
 */
@Entity
@Table(name = "prescription")
public class Prescription extends TenantScopedEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "patient_id", nullable = false, updatable = false)
  private Patient patient;

  @Column(columnDefinition = "text")
  private String notes;

  @Column(name = "prescribed_by", nullable = false, updatable = false)
  private UUID prescribedBy;

  @OneToMany(mappedBy = "prescription", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<PrescriptionItem> items = new ArrayList<>();

  protected Prescription() {
    // exigido pelo JPA
  }

  public Prescription(Clinic clinic, Patient patient, String notes, UUID prescribedBy) {
    super(clinic);
    this.patient = patient;
    this.notes = notes;
    this.prescribedBy = prescribedBy;
  }

  /** Adiciona um item e mantém os dois lados da relação consistentes. */
  public void addItem(PrescriptionItem item) {
    item.setPrescription(this);
    items.add(item);
  }

  public Patient getPatient() {
    return patient;
  }

  public String getNotes() {
    return notes;
  }

  public UUID getPrescribedBy() {
    return prescribedBy;
  }

  public List<PrescriptionItem> getItems() {
    return Collections.unmodifiableList(items);
  }
}
