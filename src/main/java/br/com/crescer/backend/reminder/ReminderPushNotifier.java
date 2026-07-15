package br.com.crescer.backend.reminder;

import br.com.crescer.backend.push.WebPushSender;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Canal de Web Push dos lembretes (item par do {@link ReminderMailer}): o {@link ReminderService}
 * decide o que avisar e para quem; aqui só se formata a notificação e se entrega ao {@link
 * WebPushSender}, que já é assíncrono.
 */
@Component
public class ReminderPushNotifier {

  private static final DateTimeFormatter DATE_TIME =
      DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

  private final WebPushSender pusher;
  private final ZoneId zone;

  public ReminderPushNotifier(WebPushSender pusher, ReminderProperties props) {
    this.pusher = pusher;
    this.zone = ZoneId.of(props.getZone());
  }

  /** O responsável tem algum dispositivo inscrito para receber push? */
  public boolean canNotify(UUID guardianId) {
    return pusher.hasSubscriptions(guardianId);
  }

  public void sendAppointmentReminder(UUID guardianId, String patientName, Instant scheduledAt) {
    String when = DATE_TIME.format(scheduledAt.atZone(zone));
    pusher.sendToGuardian(
        guardianId,
        "Lembrete de consulta",
        patientName + " tem consulta marcada para " + when + ".");
  }

  public void sendOverdueVaccineReminder(
      UUID guardianId, String patientName, List<String> overdueVaccines) {
    pusher.sendToGuardian(
        guardianId,
        "Vacina em atraso",
        "A caderneta de "
            + patientName
            + " tem vacina(s) em atraso: "
            + String.join(", ", overdueVaccines)
            + ".");
  }
}
