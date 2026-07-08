package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.CreateServiceTypeRequest;
import br.com.crescer.backend.billing.dto.ServiceTypeResponse;
import br.com.crescer.backend.billing.dto.UpdateServiceTypeRequest;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tabela de preços da clínica: listar (para o agendamento e a gestão), criar, editar e ativar/
 * desativar. Tudo escopado pela clínica atual (P-06). Editar preço não altera cobranças passadas —
 * elas guardam o valor em snapshot.
 */
@Service
public class ServiceTypeService {

  private final ServiceTypeRepository serviceTypes;
  private final ClinicRepository clinics;

  public ServiceTypeService(ServiceTypeRepository serviceTypes, ClinicRepository clinics) {
    this.serviceTypes = serviceTypes;
    this.clinics = clinics;
  }

  /** Lista os tipos: todos (gestão) ou só os ativos (dropdown de agendamento). */
  @Transactional(readOnly = true)
  public List<ServiceTypeResponse> list(boolean includeInactive) {
    List<ServiceType> found =
        includeInactive
            ? serviceTypes.findAllByOrderByNameAsc()
            : serviceTypes.findByActiveTrueOrderByNameAsc();
    return found.stream().map(ServiceTypeMapper::toResponse).toList();
  }

  @Transactional
  public ServiceTypeResponse create(CreateServiceTypeRequest request) {
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    ServiceType created =
        serviceTypes.save(
            new ServiceType(
                clinic, request.name(), request.description(), request.price(), request.kind()));
    return ServiceTypeMapper.toResponse(created);
  }

  @Transactional
  public ServiceTypeResponse update(UUID id, UpdateServiceTypeRequest request) {
    ServiceType serviceType = scoped(id);
    serviceType.update(request.name(), request.description(), request.price(), request.kind());
    return ServiceTypeMapper.toResponse(serviceType);
  }

  @Transactional
  public ServiceTypeResponse setActive(UUID id, boolean active) {
    ServiceType serviceType = scoped(id);
    serviceType.setActive(active);
    return ServiceTypeMapper.toResponse(serviceType);
  }

  private ServiceType scoped(UUID id) {
    return serviceTypes
        .findScopedById(id)
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Tipo de atendimento não encontrado."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
