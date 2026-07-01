package br.com.crescer.backend.vaccine.catalog;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.vaccine.catalog.dto.CreateVaccineCatalogRequest;
import br.com.crescer.backend.vaccine.catalog.dto.UpdateVaccineCatalogRequest;
import br.com.crescer.backend.vaccine.catalog.dto.VaccineCatalogResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Cadastro de vacinas da clínica, sempre escopado pela clínica do tenant atual (P-06). */
@Service
public class VaccineCatalogService {

  private final VaccineCatalogRepository catalog;
  private final ClinicRepository clinics;
  private final VaccineCatalogMapper mapper;

  public VaccineCatalogService(
      VaccineCatalogRepository catalog, ClinicRepository clinics, VaccineCatalogMapper mapper) {
    this.catalog = catalog;
    this.clinics = clinics;
    this.mapper = mapper;
  }

  @Transactional(readOnly = true)
  public List<VaccineCatalogResponse> list() {
    return catalog.findAllScoped().stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public VaccineCatalogResponse create(CreateVaccineCatalogRequest request) {
    if (catalog.existsByCodeScoped(request.code())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Já existe uma vacina com este código.");
    }
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    VaccineCatalogEntry entry =
        new VaccineCatalogEntry(clinic, request.code(), request.name(), request.manufacturer());
    return mapper.toResponse(catalog.save(entry));
  }

  @Transactional
  public VaccineCatalogResponse update(UUID id, UpdateVaccineCatalogRequest request) {
    VaccineCatalogEntry entry = findScoped(id);
    if (!entry.getCode().equals(request.code())
        && catalog.existsByCodeExcluding(request.code(), id)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Já existe uma vacina com este código.");
    }
    entry.setCode(request.code());
    entry.setName(request.name());
    entry.setManufacturer(request.manufacturer());
    return mapper.toResponse(entry);
  }

  @Transactional
  public void delete(UUID id) {
    catalog.delete(findScoped(id));
  }

  private VaccineCatalogEntry findScoped(UUID id) {
    return catalog
        .findScopedById(id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vacina não encontrada."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
