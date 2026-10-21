package br.com.crescer.backend.guardian;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.guardian.dto.CreateGuardianLinkRequest;
import br.com.crescer.backend.guardian.dto.GuardianLinkResponse;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.tenant.TenantContext;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Vincula responsáveis a crianças registrando o consentimento LGPD (RN-14). A criança precisa ser
 * acessível ao ator (clínica e, para o médico, o vínculo) e o responsável pertencer à clínica atual
 * — buscas escopadas garantem isso (P-06), então não há como vincular entidades fora do escopo.
 */
@Service
public class GuardianLinkService {

  private final GuardianPatientLinkRepository links;
  private final PatientAccessService patientAccess;
  private final GuardianRepository guardians;
  private final ClinicRepository clinics;
  private final GuardianLinkMapper mapper;

  public GuardianLinkService(
      GuardianPatientLinkRepository links,
      PatientAccessService patientAccess,
      GuardianRepository guardians,
      ClinicRepository clinics,
      GuardianLinkMapper mapper) {
    this.links = links;
    this.patientAccess = patientAccess;
    this.guardians = guardians;
    this.clinics = clinics;
    this.mapper = mapper;
  }

  @Transactional
  public GuardianLinkResponse link(UUID patientId, CreateGuardianLinkRequest request) {
    return link(patientAccess.requireAccessible(patientId), request);
  }

  /**
   * Vincula o responsável a um paciente já resolvido pelo chamador. Existe para o cadastro, em que
   * a criança acabou de ser criada na mesma transação: quem cadastra pode estar atribuindo a
   * criança a outro médico e, portanto, não alcançá-la pela regra de acesso — e o cadastro não pode
   * falhar por isso. Fora desse caso, use {@link #link(UUID, CreateGuardianLinkRequest)}.
   */
  @Transactional
  public GuardianLinkResponse link(Patient patient, CreateGuardianLinkRequest request) {
    Guardian guardian = scopedGuardian(request.guardianId());

    if (links.existsByPatientIdAndGuardianId(patient.getId(), request.guardianId())) {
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
    patientAccess.requireAccessible(patientId); // criança fora do escopo do ator → 404
    return links.findByPatient(patientId).stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public void unlink(UUID patientId, UUID guardianId) {
    patientAccess.requireAccessible(patientId);
    GuardianPatientLink link =
        links
            .findScoped(patientId, guardianId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vínculo não encontrado."));
    links.delete(link);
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
