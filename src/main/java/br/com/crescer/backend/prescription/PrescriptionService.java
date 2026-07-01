package br.com.crescer.backend.prescription;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.prescription.dto.CreatePrescriptionItemRequest;
import br.com.crescer.backend.prescription.dto.CreatePrescriptionRequest;
import br.com.crescer.backend.prescription.dto.PrescriptionItemResponse;
import br.com.crescer.backend.prescription.dto.PrescriptionResponse;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Emite e consulta prescrições. Emitir é ato do médico (RN-03); prescrição não se edita — correção
 * é uma nova prescrição. Tudo escopado pela clínica do paciente (P-06).
 */
@Service
public class PrescriptionService {

  private final PrescriptionRepository prescriptions;
  private final PatientRepository patients;
  private final ClinicRepository clinics;

  public PrescriptionService(
      PrescriptionRepository prescriptions, PatientRepository patients, ClinicRepository clinics) {
    this.prescriptions = prescriptions;
    this.patients = patients;
    this.clinics = clinics;
  }

  @Transactional
  public PrescriptionResponse create(
      UUID patientId, CreatePrescriptionRequest request, UUID doctorId) {
    Patient patient = scopedPatient(patientId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());

    Prescription prescription = new Prescription(clinic, patient, request.notes(), doctorId);
    for (CreatePrescriptionItemRequest item : request.items()) {
      prescription.addItem(
          new PrescriptionItem(
              clinic,
              item.medicationName(),
              item.dosage(),
              item.route(),
              item.frequency(),
              item.durationDays(),
              item.instructions()));
    }
    return toResponse(prescriptions.save(prescription));
  }

  @Transactional(readOnly = true)
  public List<PrescriptionResponse> list(UUID patientId) {
    scopedPatient(patientId);
    return prescriptions.findByPatient(patientId).stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public PrescriptionResponse get(UUID patientId, UUID prescriptionId) {
    scopedPatient(patientId);
    return prescriptions
        .findScoped(patientId, prescriptionId)
        .map(this::toResponse)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Prescrição não encontrada."));
  }

  /**
   * Exclui uma prescrição emitida por engano. Poder exclusivo do ADMIN (gate no controller); a
   * exclusão (e seus itens, em cascata) fica registrada na auditoria. Escopado pelo paciente
   * (P-06).
   */
  @Transactional
  public void delete(UUID patientId, UUID prescriptionId) {
    scopedPatient(patientId);
    Prescription prescription =
        prescriptions
            .findScoped(patientId, prescriptionId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Prescrição não encontrada."));
    prescriptions.delete(prescription);
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private PrescriptionResponse toResponse(Prescription p) {
    List<PrescriptionItemResponse> items =
        p.getItems().stream()
            .map(
                i ->
                    new PrescriptionItemResponse(
                        i.getId(),
                        i.getMedicationName(),
                        i.getDosage(),
                        i.getRoute(),
                        i.getFrequency(),
                        i.getDurationDays(),
                        i.getInstructions()))
            .toList();
    return new PrescriptionResponse(
        p.getId(), p.getPrescribedBy(), p.getNotes(), p.getCreatedAt(), items);
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
