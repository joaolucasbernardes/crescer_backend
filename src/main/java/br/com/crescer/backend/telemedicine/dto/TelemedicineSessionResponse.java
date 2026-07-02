package br.com.crescer.backend.telemedicine.dto;

import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.time.Instant;

/**
 * Situação da sala de teleconsulta — o que a tela de espera do responsável consulta em polling. Não
 * expõe o {@code room_name}: o acesso à sala vem só do token emitido no join.
 */
public record TelemedicineSessionResponse(
    TelemedicineStatus status, Instant scheduledAt, Instant startedAt, Instant endedAt) {}
