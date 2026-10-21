package br.com.crescer.backend.consultation;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.common.web.PagedResponse;
import br.com.crescer.backend.consultation.dto.ConsultationResponse;
import br.com.crescer.backend.consultation.dto.CreateConsultationRequest;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.tenant.TenantContext;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Registra e lê consultas de um paciente, sempre escopadas pela clínica e pelo vínculo do médico
 * (P-06). O paciente é validado antes de tudo — inclusive na busca de uma consulta pelo id, que as
 * evoluções reaproveitam — então não há como ler ou registrar consulta de criança fora do escopo.
 */
@Service
public class ConsultationService {

  private final ConsultationRepository consultations;
  private final PatientAccessService patientAccess;
  private final ClinicRepository clinics;
  private final ConsultationMapper mapper;

  public ConsultationService(
      ConsultationRepository consultations,
      PatientAccessService patientAccess,
      ClinicRepository clinics,
      ConsultationMapper mapper) {
    this.consultations = consultations;
    this.patientAccess = patientAccess;
    this.clinics = clinics;
    this.mapper = mapper;
  }

  @Transactional
  public ConsultationResponse create(UUID patientId, CreateConsultationRequest request) {
    Patient patient = scopedPatient(patientId);
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    Consultation consultation =
        new Consultation(
            clinic, patient, request.type(), request.occurredAt(), request.chiefComplaint());
    return mapper.toResponse(consultations.save(consultation));
  }

  @Transactional(readOnly = true)
  public PagedResponse<ConsultationResponse> list(UUID patientId, Pageable pageable) {
    scopedPatient(patientId);
    return PagedResponse.from(consultations.findByPatient(patientId, pageable), mapper::toResponse);
  }

  @Transactional(readOnly = true)
  public ConsultationResponse get(UUID patientId, UUID consultationId) {
    return mapper.toResponse(scopedConsultation(patientId, consultationId));
  }

  /** Busca a consulta escopada; usada também por outras camadas (ex.: evoluções). */
  @Transactional(readOnly = true)
  public Consultation scopedConsultation(UUID patientId, UUID consultationId) {
    scopedPatient(patientId);
    return consultations
        .findScoped(patientId, consultationId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Consulta não encontrada."));
  }

  private Patient scopedPatient(UUID patientId) {
    return patientAccess.requireAccessible(patientId);
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
