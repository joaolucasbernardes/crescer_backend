package br.com.crescer.backend.notification.dto;

import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Lembrete de teleconsulta prestes a começar (ou já no ar): consulta de telemedicina cuja janela de
 * entrada contém o momento atual. O balão correspondente é persistente até o médico fechá-lo.
 */
public record TelemedicineNotification(
    UUID appointmentId,
    UUID patientId,
    String patientName,
    Instant scheduledAt,
    TelemedicineStatus status) {}
