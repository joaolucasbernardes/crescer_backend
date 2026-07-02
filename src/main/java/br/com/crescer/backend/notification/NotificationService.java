package br.com.crescer.backend.notification;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.appointment.AppointmentStatus;
import br.com.crescer.backend.message.MessageRepository;
import br.com.crescer.backend.notification.dto.NotificationsResponse;
import br.com.crescer.backend.notification.dto.TelemedicineNotification;
import br.com.crescer.backend.notification.dto.UnreadMessageNotification;
import br.com.crescer.backend.telemedicine.TelemedicineProperties;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.telemedicine.TelemedicineStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notificações do painel do médico. Só agrega leitura, sem persistir nada: mensagens do responsável
 * ainda não lidas e teleconsultas na janela de entrada. O isolamento por clínica vem do filtro de
 * tenant que já escopa as consultas (P-06), então o painel só enxerga a própria clínica.
 */
@Service
public class NotificationService {

  /** Teto de mensagens no dock — o resto o médico vê na aba Mensagens do prontuário. */
  private static final int MAX_UNREAD = 20;

  private final MessageRepository messages;
  private final AppointmentRepository appointments;
  private final TelemedicineSessionRepository sessions;
  private final TelemedicineProperties telemedicine;

  public NotificationService(
      MessageRepository messages,
      AppointmentRepository appointments,
      TelemedicineSessionRepository sessions,
      TelemedicineProperties telemedicine) {
    this.messages = messages;
    this.appointments = appointments;
    this.sessions = sessions;
    this.telemedicine = telemedicine;
  }

  @Transactional(readOnly = true)
  public NotificationsResponse current() {
    return new NotificationsResponse(unreadMessages(), telemedicineNow());
  }

  private List<UnreadMessageNotification> unreadMessages() {
    return messages.findUnreadForClinic(PageRequest.of(0, MAX_UNREAD));
  }

  /**
   * Teleconsultas cuja janela de entrada ({@code [scheduledAt − joinBefore, scheduledAt +
   * joinAfter]}) contém o momento atual e cuja sala ainda está aberta (WAITING/LIVE). Reusa a mesma
   * janela do fluxo de entrada na sala, para o lembrete só aparecer quando dá para entrar de fato.
   */
  private List<TelemedicineNotification> telemedicineNow() {
    Instant now = Instant.now();
    Instant from = now.minus(telemedicine.getJoinAfter());
    Instant to = now.plus(telemedicine.getJoinBefore());

    List<Appointment> upcoming =
        appointments.findAgenda(from, to).stream()
            .filter(a -> a.getModality() == AppointmentModality.TELEMEDICINE)
            .filter(NotificationService::isActive)
            .toList();
    if (upcoming.isEmpty()) {
      return List.of();
    }

    List<UUID> ids = upcoming.stream().map(Appointment::getId).toList();
    Map<UUID, TelemedicineStatus> statusByAppointment =
        sessions.findByAppointmentIds(ids).stream()
            .collect(
                Collectors.toMap(s -> s.getAppointment().getId(), TelemedicineSession::getStatus));

    return upcoming.stream()
        .filter(a -> isOpen(statusByAppointment.get(a.getId())))
        .map(
            a ->
                new TelemedicineNotification(
                    a.getId(),
                    a.getPatient().getId(),
                    a.getPatient().getFullName(),
                    a.getScheduledAt(),
                    statusByAppointment.get(a.getId())))
        .toList();
  }

  private static boolean isActive(Appointment a) {
    return a.getStatus() == AppointmentStatus.SCHEDULED
        || a.getStatus() == AppointmentStatus.CONFIRMED;
  }

  private static boolean isOpen(TelemedicineStatus status) {
    return status == TelemedicineStatus.WAITING || status == TelemedicineStatus.LIVE;
  }
}
