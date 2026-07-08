package br.com.crescer.backend.billing;

import br.com.crescer.backend.billing.dto.ServiceTypeResponse;

/** Converte o tipo de atendimento em resposta. Estático, sem regra de negócio. */
public final class ServiceTypeMapper {

  private ServiceTypeMapper() {}

  public static ServiceTypeResponse toResponse(ServiceType s) {
    return new ServiceTypeResponse(
        s.getId(), s.getName(), s.getDescription(), s.getPrice(), s.getKind(), s.isActive());
  }
}
