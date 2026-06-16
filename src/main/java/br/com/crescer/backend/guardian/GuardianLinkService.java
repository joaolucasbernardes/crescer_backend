package br.com.crescer.backend.guardian;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.guardian.dto.CreateGuardianLinkRequest;
import br.com.crescer.backend.guardian.dto.GuardianLinkResponse;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Vincula responsáveis a crianças registrando o consentimento LGPD (RN-14). Tanto a criança quanto
 * o responsável precisam pertencer à clínica atual — buscas escopadas garantem isso (P-06), então
 * não há como vincular entidades de outra clínica.
 */
@Service
public class GuardianLinkService {

  private final GuardianPatientLinkRepository links;
  private final PatientRepository patients;
  private final GuardianRepository guardians;
  private final ClinicRepository clinics;
  private final GuardianLinkMapper mapper;

  public GuardianLinkService(
      GuardianPatientLinkRepository links,
      PatientRepository patients,
      GuardianRepository guardians,
      ClinicRepository clinics,
      GuardianLinkMapper mapper) {
    this.links = links;
    this.patients = patients;
    this.guardians = guardians;
    this.clinics = clinics;
    this.mapper = mapper;
  }

  @Transactional
  public GuardianLinkResponse link(UUID patientId, CreateGuardianLinkRequest request) {
    Patient patient = scopedPatient(patientId);
    Guardian guardian = scopedGuardian(request.guardianId());

    if (links.existsByPatientIdAndGuardianId(patientId, request.guardianId())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Responsável já vinculado a esta criança.");
    }

    Clinic clinic = clinics.getReferenceById(currentClinicId());
    GuardianPatientLink link =
        new GuardianPatientLink(
            clinic,
            guardian,
            patient,
            request.relationship(),
            request.consentTermVersion(),
            Instant.now());
    return mapper.toResponse(links.save(link));
  }

  @Transactional(readOnly = true)
  public List<GuardianLinkResponse> listByPatient(UUID patientId) {
    scopedPatient(patientId); // garante que a criança existe na clínica atual
    return links.findByPatient(patientId).stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public void unlink(UUID patientId, UUID guardianId) {
    GuardianPatientLink link =
        links
            .findScoped(patientId, guardianId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vínculo não encontrado."));
    links.delete(link);
  }

  private Patient scopedPatient(UUID patientId) {
    return patients
        .findScopedById(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private Guardian scopedGuardian(UUID guardianId) {
    return guardians
        .findScopedById(guardianId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Responsável não encontrado."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
