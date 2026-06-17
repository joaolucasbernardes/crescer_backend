package br.com.crescer.backend.allergy;

import br.com.crescer.backend.allergy.dto.AllergyResponse;
import br.com.crescer.backend.allergy.dto.CreateAllergyRequest;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Registra e lista alergias de um paciente, sempre escopadas pela clínica atual (P-06). */
@Service
public class AllergyService {

  private final AllergyRepository allergies;
  private final PatientRepository patients;
  private final ClinicRepository clinics;

  public AllergyService(
      AllergyRepository allergies, PatientRepository patients, ClinicRepository clinics) {
    this.allergies = allergies;
    this.patients = patients;
    this.clinics = clinics;
  }

  @Transactional
  public AllergyResponse create(UUID patientId, CreateAllergyRequest request) {
    Patient patient = scopedPatient(patientId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Allergy allergy =
        allergies.save(
            new Allergy(
                clinic,
                patient,
                request.substance(),
                request.reaction(),
                request.severity(),
                request.recordedOn()));
    return toResponse(allergy);
  }

  @Transactional(readOnly = true)
  public List<AllergyResponse> list(UUID patientId) {
    scopedPatient(patientId);
    return allergies.findByPatient(patientId).stream().map(AllergyService::toResponse).toList();
  }

  @Transactional
  public void delete(UUID patientId, UUID allergyId) {
    Allergy allergy =
        allergies
            .findScoped(patientId, allergyId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alergia não encontrada."));
    allergies.delete(allergy);
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private static AllergyResponse toResponse(Allergy a) {
    return new AllergyResponse(
        a.getId(),
        a.getSubstance(),
        a.getReaction(),
        a.getSeverity(),
        a.getRecordedOn(),
        a.getCreatedAt());
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
