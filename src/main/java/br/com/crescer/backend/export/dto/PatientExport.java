package br.com.crescer.backend.export.dto;

import br.com.crescer.backend.allergy.dto.AllergyResponse;
import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.evolution.dto.EvolutionResponse;
import br.com.crescer.backend.growth.dto.MeasurementResponse;
import br.com.crescer.backend.guardian.dto.GuardianLinkResponse;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.milestone.dto.AchievedMilestoneResponse;
import br.com.crescer.backend.patient.dto.PatientResponse;
import br.com.crescer.backend.prescription.dto.PrescriptionResponse;
import br.com.crescer.backend.vaccine.dto.AppliedVaccineResponse;
import java.time.Instant;
import java.util.List;

/**
 * Cópia completa dos dados de um paciente, para atender ao direito de portabilidade do titular
 * (RN-17 / LGPD). Agrega o prontuário longitudinal num único documento exportável.
 */
public record PatientExport(
    Instant generatedAt,
    PatientResponse patient,
    List<GuardianLinkResponse> guardians,
    List<AllergyResponse> allergies,
    List<MeasurementResponse> measurements,
    List<AppliedVaccineResponse> vaccines,
    List<AchievedMilestoneResponse> milestones,
    List<PrescriptionResponse> prescriptions,
    List<AppointmentResponse> appointments,
    List<MessageResponse> messages,
    List<AttachmentResponse> attachments,
    List<ConsultationExport> consultations) {

  /** Uma consulta e as evoluções clínicas registradas nela. */
  public record ConsultationExport(
      br.com.crescer.backend.consultation.dto.ConsultationResponse consultation,
      List<EvolutionResponse> evolutions) {}
}
