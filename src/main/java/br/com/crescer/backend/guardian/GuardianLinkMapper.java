package br.com.crescer.backend.guardian;

import br.com.crescer.backend.guardian.dto.GuardianLinkResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Converte o vínculo para o DTO, achatando os dados do responsável. */
@Mapper(componentModel = "spring")
public interface GuardianLinkMapper {

  @Mapping(target = "guardianId", source = "guardian.id")
  @Mapping(target = "guardianName", source = "guardian.fullName")
  GuardianLinkResponse toResponse(GuardianPatientLink link);
}
