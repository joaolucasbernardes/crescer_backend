package br.com.crescer.backend.consultation;

import br.com.crescer.backend.consultation.dto.ConsultationResponse;
import org.mapstruct.Mapper;

/** Converte a entidade {@link Consultation} para o DTO de resposta. */
@Mapper(componentModel = "spring")
public interface ConsultationMapper {

  ConsultationResponse toResponse(Consultation consultation);
}
