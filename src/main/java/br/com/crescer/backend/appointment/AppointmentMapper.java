package br.com.crescer.backend.appointment;

import br.com.crescer.backend.appointment.dto.AppointmentResponse;
import br.com.crescer.backend.billing.ServiceType;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import br.com.crescer.backend.user.User;

/**
 * Converte agendamento em resposta. A situação da sala ({@code telemedicineStatus}) vem de fora (a
 * sessão é uma entidade à parte) e é nula em consulta presencial. Estático e compartilhado pelo
 * fluxo do médico e o do responsável, para não duplicar a regra.
 */
public final class AppointmentMapper {

  private AppointmentMapper() {}

  public static AppointmentResponse toResponse(
      Appointment a, TelemedicineStatus telemedicineStatus) {
    User professional = a.getProfessional();
    ServiceType serviceType = a.getServiceType();
    return new AppointmentResponse(
        a.getId(),
        a.getPatient().getId(),
        a.getPatient().getFullName(),
        a.getScheduledAt(),
        a.getReason(),
        a.getStatus(),
        a.getModality(),
        professional == null ? null : professional.getId(),
        professional == null ? null : professional.getName(),
        serviceType == null ? null : serviceType.getId(),
        serviceType == null ? null : serviceType.getName(),
        serviceType == null ? null : serviceType.getPrice(),
        telemedicineStatus,
        a.getCreatedAt());
  }
}
