package br.com.crescer.backend.triage;

import br.com.crescer.backend.triage.dto.TriageResponse;

/** Converte a triagem para o DTO da API (nunca a entidade crua). */
public final class TriageMapper {

  private TriageMapper() {}

  public static TriageResponse toResponse(AppointmentTriage triage) {
    return new TriageResponse(
        triage.getId(),
        triage.getAppointment().getId(),
        triage.getMainComplaint(),
        triage.getSymptoms(),
        triage.getStartedDaysAgo(),
        triage.getMedications(),
        triage.getQuestions(),
        triage.getGuardian().getFullName(),
        triage.getUpdatedAt());
  }
}
