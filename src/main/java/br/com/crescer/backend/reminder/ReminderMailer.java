package br.com.crescer.backend.reminder;

import br.com.crescer.backend.email.EmailSender;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Compõe e envia os lembretes ao responsável, fora do ciclo da requisição ({@code @Async}, Seção
 * 11). É o canal de entrega dos lembretes — hoje e-mail; um canal de Web Push plugaria aqui, com a
 * mesma origem (o {@link ReminderService} decide o que e para quem, o mailer só formata e envia).
 */
@Component
public class ReminderMailer {

  private static final DateTimeFormatter DATE_TIME =
      DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
  private static final String PERIOD_BREAK = ".\n\n";

  private final EmailSender email;
  private final ZoneId zone;

  public ReminderMailer(EmailSender email, ReminderProperties props) {
    this.email = email;
    this.zone = ZoneId.of(props.getZone());
  }

  @Async
  public void sendAppointmentReminder(
      String recipientEmail, String guardianName, String patientName, Instant scheduledAt) {
    String when = DATE_TIME.format(scheduledAt.atZone(zone));
    String body =
        "Olá, "
            + guardianName
            + PERIOD_BREAK
            + "Lembrete: "
            + patientName
            + " tem consulta marcada para "
            + when
            + PERIOD_BREAK
            + "Se precisar remarcar, entre em contato com o consultório.";
    email.send(recipientEmail, "Lembrete de consulta — Crescer", body);
  }

  @Async
  public void sendOverdueVaccineReminder(
      String recipientEmail,
      String guardianName,
      String patientName,
      List<String> overdueVaccines) {
    String body =
        "Olá, "
            + guardianName
            + PERIOD_BREAK
            + "A caderneta de "
            + patientName
            + " tem vacina(s) em atraso: "
            + String.join(", ", overdueVaccines)
            + PERIOD_BREAK
            + "Procure o consultório para colocar o calendário em dia.";
    email.send(recipientEmail, "Vacina em atraso — Crescer", body);
  }
}
