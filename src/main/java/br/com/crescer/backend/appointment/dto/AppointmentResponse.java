package br.com.crescer.backend.appointment.dto;

import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Agendamento. Inclui o nome do paciente para a agenda exibir de quem é a consulta e, na
 * telemedicina, o médico responsável e a situação da sala ({@code telemedicineStatus} nulo quando
 * presencial). O tipo de atendimento ({@code serviceName}/{@code servicePrice}) é nulo quando não
 * informado.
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
    UUID serviceTypeId,
    String serviceName,
    BigDecimal servicePrice,
    TelemedicineStatus telemedicineStatus,
    Instant createdAt) {}
