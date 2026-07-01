package br.com.crescer.backend.guardian;

import br.com.crescer.backend.guardian.dto.AddressResponse;
import br.com.crescer.backend.guardian.dto.GuardianResponse;
import org.mapstruct.Mapper;

/** Converte a entidade {@link Guardian} para o DTO de resposta. */
@Mapper(componentModel = "spring")
public interface GuardianMapper {

  GuardianResponse toResponse(Guardian guardian);

  AddressResponse toResponse(Address address);
}
