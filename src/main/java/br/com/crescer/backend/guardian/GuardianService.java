package br.com.crescer.backend.guardian;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.guardian.dto.CreateGuardianRequest;
import br.com.crescer.backend.guardian.dto.GuardianResponse;
import br.com.crescer.backend.guardian.dto.UpdateGuardianRequest;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Regras de cadastro de responsáveis, sempre escopadas pela clínica do tenant atual (P-06). */
@Service
public class GuardianService {

  private final GuardianRepository guardians;
  private final ClinicRepository clinics;
  private final GuardianMapper mapper;

  public GuardianService(
      GuardianRepository guardians, ClinicRepository clinics, GuardianMapper mapper) {
    this.guardians = guardians;
    this.clinics = clinics;
    this.mapper = mapper;
  }

  @Transactional
  public GuardianResponse create(CreateGuardianRequest request) {
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Guardian guardian =
        new Guardian(clinic, request.fullName(), request.cpf(), request.email(), request.phone());
    return mapper.toResponse(guardians.save(guardian));
  }

  @Transactional(readOnly = true)
  public GuardianResponse get(UUID id) {
    return mapper.toResponse(findScoped(id));
  }

  @Transactional(readOnly = true)
  public PagedResponse<GuardianResponse> list(Pageable pageable) {
    return PagedResponse.from(guardians.findAllScoped(pageable), mapper::toResponse);
  }

  @Transactional
  public GuardianResponse update(UUID id, UpdateGuardianRequest request) {
    Guardian guardian = findScoped(id);
    guardian.setFullName(request.fullName());
    guardian.setCpf(request.cpf());
    guardian.setEmail(request.email());
    guardian.setPhone(request.phone());
    return mapper.toResponse(guardian);
  }

  @Transactional
  public void delete(UUID id) {
    guardians.delete(findScoped(id));
  }

  private Guardian findScoped(UUID id) {
    return guardians
        .findScopedById(id)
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
