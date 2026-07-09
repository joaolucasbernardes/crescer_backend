package br.com.crescer.backend.appointment.dto;

import br.com.crescer.backend.appointment.AppointmentModality;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Dados para agendar uma consulta. O {@code professionalId} (médico responsável) é obrigatório e
 * precisa estar vinculado ao paciente — validado no serviço. Na telemedicina ele é também o
 * anfitrião da sala. O {@code serviceTypeId} (tipo de atendimento) é opcional e define o valor
 * cobrado ao concluir.
 */
public record ScheduleAppointmentRequest(
    @NotNull @Future Instant scheduledAt,
    @Size(max = 300) String reason,
    @NotNull AppointmentModality modality,
    @NotNull UUID professionalId,
    UUID serviceTypeId) {}
