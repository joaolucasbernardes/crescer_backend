package br.com.crescer.backend.evolution;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.consultation.Consultation;
import br.com.crescer.backend.consultation.ConsultationService;
import br.com.crescer.backend.evolution.dto.AddendumResponse;
import br.com.crescer.backend.evolution.dto.EvolutionResponse;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Regras das evoluções clínicas. Imutabilidade do registro assinado (RN-01/02): rascunho pode ser
 * editado; depois de assinado, só se acrescenta adendo datado. A assinatura é do médico (RN-03).
 * Tudo escopado por clínica (P-06) via consulta/paciente validados.
 */
@Service
public class EvolutionService {

  private final EvolutionRepository evolutions;
  private final EvolutionAddendumRepository addenda;
  private final ConsultationService consultations;
  private final ClinicRepository clinics;
  private final UserRepository users;

  public EvolutionService(
      EvolutionRepository evolutions,
      EvolutionAddendumRepository addenda,
      ConsultationService consultations,
      ClinicRepository clinics,
      UserRepository users) {
    this.evolutions = evolutions;
    this.addenda = addenda;
    this.consultations = consultations;
    this.clinics = clinics;
    this.users = users;
  }

  @Transactional
  public EvolutionResponse create(UUID patientId, UUID consultationId, String content) {
    Consultation consultation = consultations.scopedConsultation(patientId, consultationId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Evolution evolution = evolutions.save(new Evolution(clinic, consultation, content));
    return toResponse(evolution);
  }

  @Transactional(readOnly = true)
  public List<EvolutionResponse> list(UUID patientId, UUID consultationId) {
    consultations.scopedConsultation(patientId, consultationId);
    return evolutions.findByConsultation(consultationId).stream().map(this::toResponse).toList();
  }

  @Transactional(readOnly = true)
  public EvolutionResponse get(UUID patientId, UUID consultationId, UUID evolutionId) {
    return toResponse(scoped(patientId, consultationId, evolutionId));
  }

  @Transactional
  public EvolutionResponse updateDraft(
      UUID patientId, UUID consultationId, UUID evolutionId, String content) {
    Evolution evolution = scoped(patientId, consultationId, evolutionId);
    if (evolution.isSigned()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Evolução assinada não pode ser editada; registre um adendo.");
    }
    evolution.setContent(content);
    return toResponse(evolution);
  }

  @Transactional
  public EvolutionResponse sign(
      UUID patientId, UUID consultationId, UUID evolutionId, UUID doctorId) {
    Evolution evolution = scoped(patientId, consultationId, evolutionId);
    if (evolution.isSigned()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Evolução já assinada.");
    }
    evolution.sign(users.getReferenceById(doctorId), Instant.now());
    return toResponse(evolution);
  }

  @Transactional
  public AddendumResponse addAddendum(
      UUID patientId, UUID consultationId, UUID evolutionId, String content, UUID doctorId) {
    Evolution evolution = scoped(patientId, consultationId, evolutionId);
    if (!evolution.isSigned()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Adendo só em evolução assinada; edite o rascunho.");
    }
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    EvolutionAddendum addendum =
        addenda.save(
            new EvolutionAddendum(clinic, evolution, content, users.getReferenceById(doctorId)));
    return toAddendumResponse(addendum);
  }

  private Evolution scoped(UUID patientId, UUID consultationId, UUID evolutionId) {
    consultations.scopedConsultation(patientId, consultationId);
    return evolutions
        .findScoped(consultationId, evolutionId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Evolução não encontrada."));
  }

  private EvolutionResponse toResponse(Evolution e) {
    List<AddendumResponse> items =
        addenda.findByEvolution(e.getId()).stream().map(this::toAddendumResponse).toList();
    return new EvolutionResponse(
        e.getId(),
        e.getContent(),
        e.isSigned(),
        e.getSignedBy() == null ? null : e.getSignedBy().getId(),
        e.getSignedAt(),
        e.getCreatedAt(),
        items);
  }

  private AddendumResponse toAddendumResponse(EvolutionAddendum a) {
    return new AddendumResponse(
        a.getId(), a.getContent(), a.getAuthoredBy().getId(), a.getCreatedAt());
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
