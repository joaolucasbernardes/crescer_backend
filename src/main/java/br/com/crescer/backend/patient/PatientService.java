package br.com.crescer.backend.patient;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.patient.dto.CreatePatientRequest;
import br.com.crescer.backend.patient.dto.PatientResponse;
import br.com.crescer.backend.patient.dto.UpdatePatientRequest;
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

  public PatientService(
      PatientRepository patients, ClinicRepository clinics, PatientMapper mapper) {
    this.patients = patients;
    this.clinics = clinics;
    this.mapper = mapper;
  }

  @Transactional
  public PatientResponse create(CreatePatientRequest request) {
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Patient patient = new Patient(clinic, request.fullName(), request.birthDate(), request.sex());
    return mapper.toResponse(patients.save(patient));
  }

  @Transactional(readOnly = true)
  public PatientResponse get(UUID id) {
    return mapper.toResponse(findScoped(id));
  }

  @Transactional(readOnly = true)
  public PagedResponse<PatientResponse> list(Pageable pageable) {
    return PagedResponse.from(patients.findAllScoped(pageable), mapper::toResponse);
  }

  @Transactional
  public PatientResponse update(UUID id, UpdatePatientRequest request) {
    Patient patient = findScoped(id);
    patient.setFullName(request.fullName());
    patient.setBirthDate(request.birthDate());
    patient.setSex(request.sex());
    return mapper.toResponse(patient);
  }

  @Transactional
  public void delete(UUID id) {
    patients.delete(findScoped(id));
  }

  private Patient findScoped(UUID id) {
    return patients
        .findScopedById(id)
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
