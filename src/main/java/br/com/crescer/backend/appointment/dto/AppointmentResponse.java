package br.com.crescer.backend.appointment.dto;

import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Agendamento. Inclui o nome do paciente para a agenda exibir de quem é a consulta e, na
 * telemedicina, o médico responsável e a situação da sala ({@code telemedicineStatus} nulo quando
 * presencial).
 */
public record AppointmentResponse(
    UUID id,
    UUID patientId,
    String patientName,
    Instant scheduledAt,
    String reason,
    AppointmentStatus status,
    AppointmentModality modality,
    UUID professionalId,
    String professionalName,
    TelemedicineStatus telemedicineStatus,
    Instant createdAt) {}
