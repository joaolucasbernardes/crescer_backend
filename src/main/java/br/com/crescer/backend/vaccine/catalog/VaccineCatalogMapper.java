package br.com.crescer.backend.vaccine.catalog;

import br.com.crescer.backend.vaccine.catalog.dto.VaccineCatalogResponse;
import org.mapstruct.Mapper;

/** Converte a entidade do catálogo para o DTO de resposta. */
@Mapper(componentModel = "spring")
public interface VaccineCatalogMapper {

  VaccineCatalogResponse toResponse(VaccineCatalogEntry entry);
}
