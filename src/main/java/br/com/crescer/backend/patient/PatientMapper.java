package br.com.crescer.backend.patient;

import br.com.crescer.backend.patient.dto.PatientResponse;
import org.mapstruct.Mapper;

/** Converte a entidade {@link Patient} para o DTO de resposta. */
@Mapper(componentModel = "spring")
public interface PatientMapper {

  PatientResponse toResponse(Patient patient);
}
