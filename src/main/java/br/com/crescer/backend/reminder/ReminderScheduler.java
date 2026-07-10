package br.com.crescer.backend.reminder;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Dispara os lembretes uma vez por dia, fora do ciclo da requisição (Seção 11). Horário e fuso são
 * configuráveis ({@code crescer.reminder.cron}/{@code .zone}); o padrão é 08:00 no horário de
 * Brasília. A varredura em si vive no {@link ReminderService}; aqui é só o gatilho.
 */
@Component
public class ReminderScheduler {

  private static final Logger LOG = LoggerFactory.getLogger(ReminderScheduler.class);

  private final ReminderService reminders;
  private final ReminderProperties props;

  public ReminderScheduler(ReminderService reminders, ReminderProperties props) {
    this.reminders = reminders;
    this.props = props;
  }

  @Scheduled(
      cron = "${crescer.reminder.cron:0 0 8 * * *}",
      zone = "${crescer.reminder.zone:America/Sao_Paulo}")
  public void dispatch() {
    if (!props.isEnabled()) {
      return;
    }
    int appointmentReminders = reminders.remindUpcomingAppointments();
    int vaccineReminders = reminders.remindOverdueVaccines();
    if (appointmentReminders > 0 || vaccineReminders > 0) {
      LOG.info(
          "Lembretes enviados: {} de consulta, {} de vacina atrasada.",
          appointmentReminders,
          vaccineReminders);
    }
  }
}
