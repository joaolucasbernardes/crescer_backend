package br.com.crescer.backend.patient;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.guardian.GuardianLinkService;
import br.com.crescer.backend.guardian.GuardianService;
import br.com.crescer.backend.guardian.dto.CreateGuardianLinkRequest;
import br.com.crescer.backend.guardian.dto.CreateGuardianRequest;
import br.com.crescer.backend.guardian.dto.GuardianResponse;
import br.com.crescer.backend.patient.dto.CreatePatientRequest;
import br.com.crescer.backend.patient.dto.PatientResponse;
import br.com.crescer.backend.patient.dto.PrimaryGuardianRequest;
import br.com.crescer.backend.patient.dto.UpdatePatientRequest;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Regras de cadastro de pacientes. Todo acesso é escopado pela clínica do tenant atual (P-06): a
 * criação fixa o {@code clinic_id} da clínica corrente e as buscas usam consultas que respeitam o
 * filtro de tenant — nunca {@code findById}/{@code deleteById} (que ignoram o filtro).
 */
@Service
public class PatientService {

  private final PatientRepository patients;
  private final ClinicRepository clinics;
  private final PatientMapper mapper;
  private final GuardianService guardians;
  private final GuardianLinkService guardianLinks;

  public PatientService(
      PatientRepository patients,
      ClinicRepository clinics,
      PatientMapper mapper,
      GuardianService guardians,
      GuardianLinkService guardianLinks) {
    this.patients = patients;
    this.clinics = clinics;
    this.mapper = mapper;
    this.guardians = guardians;
    this.guardianLinks = guardianLinks;
  }

  /**
   * Cadastra o paciente já vinculado ao responsável legal, numa única transação. A invariante "toda
   * criança tem ao menos um responsável com consentimento" (RN-14) é garantida aqui, na camada de
   * dados — não só na tela: sem o bloco do responsável a criação falha na validação (400).
   */
  @Transactional
  public PatientResponse create(CreatePatientRequest request) {
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Patient patient =
        patients.save(new Patient(clinic, request.fullName(), request.birthDate(), request.sex()));

    PrimaryGuardianRequest g = request.guardian();
    GuardianResponse guardian =
        guardians.create(
            new CreateGuardianRequest(g.fullName(), g.cpf(), g.email(), g.phone(), g.address()));
    guardianLinks.link(
        patient.getId(),
        new CreateGuardianLinkRequest(guardian.id(), g.relationship(), g.consentTermVersion()));

    return mapper.toResponse(patient);
  }

  @Transactional(readOnly = true)
  public PatientResponse get(UUID id) {
    return mapper.toResponse(findScoped(id));
  }

  @Transactional(readOnly = true)
  public PagedResponse<PatientResponse> list(Pageable pageable) {
    return PagedResponse.from(patients.findAllScoped(pageable), mapper::toResponse);
  }

  /** Listagem dos pacientes arquivados — visão administrativa (ADMIN). */
  @Transactional(readOnly = true)
  public PagedResponse<PatientResponse> listArchived(Pageable pageable) {
    return PagedResponse.from(patients.findAllArchivedScoped(pageable), mapper::toResponse);
  }

  @Transactional
  public PatientResponse update(UUID id, UpdatePatientRequest request) {
    Patient patient = findScoped(id);
    patient.setFullName(request.fullName());
    patient.setBirthDate(request.birthDate());
    patient.setSex(request.sex());
    return mapper.toResponse(patient);
  }

  /**
   * Arquiva (inativa) o paciente. Não apaga o prontuário — guarda legal obrigatória (CFM/LGPD,
   * P-05). Apenas o ADMIN chega aqui (gate no controller); a ação fica registrada na auditoria pelo
   * filtro de acesso, com o ator e o id do paciente.
   */
  @Transactional
  public PatientResponse archive(UUID id, String reason) {
    Patient patient = findAnyScoped(id);
    if (patient.isArchived()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Paciente já está arquivado.");
    }
    patient.archive(CurrentActor.id().orElse(null), reason);
    return mapper.toResponse(patient);
  }

  /** Restaura um paciente arquivado, devolvendo-o à operação do dia a dia (ADMIN). */
  @Transactional
  public PatientResponse restore(UUID id) {
    Patient patient = findAnyScoped(id);
    if (!patient.isArchived()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Paciente não está arquivado.");
    }
    patient.restore();
    return mapper.toResponse(patient);
  }

  private Patient findScoped(UUID id) {
    return patients
        .findScopedById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private Patient findAnyScoped(UUID id) {
    return patients
        .findAnyScopedById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      // Falha fechada: sem tenant não há a quem vincular o paciente (P-07).
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
