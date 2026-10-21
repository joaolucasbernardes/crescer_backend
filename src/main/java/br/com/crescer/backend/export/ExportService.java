package br.com.crescer.backend.export;

import br.com.crescer.backend.allergy.AllergyService;
import br.com.crescer.backend.appointment.AppointmentService;
import br.com.crescer.backend.attachment.AttachmentService;
import br.com.crescer.backend.consultation.ConsultationService;
import br.com.crescer.backend.consultation.dto.ConsultationResponse;
import br.com.crescer.backend.evolution.EvolutionService;
import br.com.crescer.backend.export.dto.PatientExport;
import br.com.crescer.backend.export.dto.PatientExport.ConsultationExport;
import br.com.crescer.backend.growth.MeasurementService;
import br.com.crescer.backend.guardian.GuardianLinkService;
import br.com.crescer.backend.message.MessageService;
import br.com.crescer.backend.milestone.MilestoneService;
import br.com.crescer.backend.patient.PatientService;
import br.com.crescer.backend.prescription.PrescriptionService;
import br.com.crescer.backend.vaccine.VaccinationService;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Monta a cópia completa do prontuário de um paciente (RN-17 / LGPD), reaproveitando os serviços de
 * cada módulo — assim a exportação herda o escopo por clínica (P-06) e o mapeamento já existente.
 */
@Service
public class ExportService {

  // Teto defensivo: consultas por paciente não chegam perto disso, mas evita exportar sem limite.
  private static final int MAX_CONSULTATIONS = 1000;

  private final Clock clock;
  private final PatientService patients;
  private final GuardianLinkService guardians;
  private final AllergyService allergies;
  private final MeasurementService measurements;
  private final VaccinationService vaccines;
  private final MilestoneService milestones;
  private final PrescriptionService prescriptions;
  private final AppointmentService appointments;
  private final MessageService messages;
  private final AttachmentService attachments;
  private final ConsultationService consultations;
  private final EvolutionService evolutions;

  public ExportService(
      Clock clock,
      PatientService patients,
      GuardianLinkService guardians,
      AllergyService allergies,
      MeasurementService measurements,
      VaccinationService vaccines,
      MilestoneService milestones,
      PrescriptionService prescriptions,
      AppointmentService appointments,
      MessageService messages,
      AttachmentService attachments,
      ConsultationService consultations,
      EvolutionService evolutions) {
    this.clock = clock;
    this.patients = patients;
    this.guardians = guardians;
    this.allergies = allergies;
    this.measurements = measurements;
    this.vaccines = vaccines;
    this.milestones = milestones;
    this.prescriptions = prescriptions;
    this.appointments = appointments;
    this.messages = messages;
    this.attachments = attachments;
    this.consultations = consultations;
    this.evolutions = evolutions;
  }

  @Transactional(readOnly = true)
  public PatientExport export(UUID patientId) {
    List<ConsultationExport> consultationsWithEvolutions =
        consultations.list(patientId, PageRequest.of(0, MAX_CONSULTATIONS)).content().stream()
            .map(consultation -> withEvolutions(patientId, consultation))
            .toList();

    return new PatientExport(
        Instant.now(clock),
        patients.get(patientId),
        guardians.listByPatient(patientId),
        allergies.list(patientId),
        measurements.list(patientId),
        vaccines.listApplied(patientId),
        milestones.listAchieved(patientId),
        prescriptions.list(patientId),
        appointments.listByPatient(patientId),
        messages.history(patientId),
        attachments.list(patientId),
        consultationsWithEvolutions);
  }

  private ConsultationExport withEvolutions(UUID patientId, ConsultationResponse consultation) {
    return new ConsultationExport(consultation, evolutions.list(patientId, consultation.id()));
  }
}
