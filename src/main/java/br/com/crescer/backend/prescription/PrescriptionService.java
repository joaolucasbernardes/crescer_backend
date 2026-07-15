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
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
  private final UserRepository users;

  public PrescriptionService(
      PrescriptionRepository prescriptions,
      PatientRepository patients,
      ClinicRepository clinics,
      UserRepository users) {
    this.prescriptions = prescriptions;
    this.patients = patients;
    this.clinics = clinics;
    this.users = users;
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
    Prescription saved = prescriptions.save(prescription);
    return toResponse(saved, prescriberNames(List.of(saved)));
  }

  @Transactional(readOnly = true)
  public List<PrescriptionResponse> list(UUID patientId) {
    scopedPatient(patientId);
    List<Prescription> found = prescriptions.findByPatient(patientId);
    Map<UUID, String> names = prescriberNames(found);
    return found.stream().map(p -> toResponse(p, names)).toList();
  }

  @Transactional(readOnly = true)
  public PrescriptionResponse get(UUID patientId, UUID prescriptionId) {
    scopedPatient(patientId);
    return prescriptions
        .findScoped(patientId, prescriptionId)
        .map(p -> toResponse(p, prescriberNames(List.of(p))))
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

  /** Nomes dos médicos prescritores, resolvidos em lote (evita N+1 na listagem). */
  private Map<UUID, String> prescriberNames(List<Prescription> list) {
    Set<UUID> ids = list.stream().map(Prescription::getPrescribedBy).collect(Collectors.toSet());
    return users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, User::getName));
  }

  private PrescriptionResponse toResponse(Prescription p, Map<UUID, String> prescriberNames) {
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
        p.getId(),
        p.getPrescribedBy(),
        prescriberNames.get(p.getPrescribedBy()),
        p.getNotes(),
        p.getCreatedAt(),
        items);
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
