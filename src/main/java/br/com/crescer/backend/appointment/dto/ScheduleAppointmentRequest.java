package br.com.crescer.backend.appointment.dto;

import br.com.crescer.backend.appointment.AppointmentModality;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Dados para agendar uma consulta. Na telemedicina o {@code professionalId} (médico responsável) é
 * obrigatório — validado no serviço, pois é quem inicia a sala. O {@code serviceTypeId} (tipo de
 * atendimento) é opcional e define o valor cobrado ao concluir.
 */
public record ScheduleAppointmentRequest(
    @NotNull @Future Instant scheduledAt,
    @Size(max = 300) String reason,
    @NotNull AppointmentModality modality,
    UUID professionalId,
    UUID serviceTypeId) {}
