package br.com.crescer.backend.billing;

import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentCompletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Gera a cobrança pendente quando uma consulta é concluída. Roda na transação da conclusão
 * (síncrono), então a consulta concluída e a cobrança nascem juntas. Só gera se houver tipo de
 * atendimento, e é idempotente (uma cobrança por agendamento — UNIQUE em appointment_id). O valor
 * fica em snapshot na cobrança, não muda se a tabela de preços for editada depois.
 */
@Component
public class AppointmentChargeListener {

  private final ChargeRepository charges;

  public AppointmentChargeListener(ChargeRepository charges) {
    this.charges = charges;
  }

  @EventListener
  public void onAppointmentCompleted(AppointmentCompletedEvent event) {
    Appointment appointment = event.appointment();
    ServiceType serviceType = appointment.getServiceType();
    if (serviceType == null) {
      return;
    }
    if (charges.existsByAppointmentId(appointment.getId())) {
      return;
    }
    charges.save(
        new Charge(
            appointment.getClinic(),
            appointment.getPatient(),
            appointment,
            serviceType,
            serviceType.getName(),
            serviceType.getPrice(),
            null,
            null));
  }
}
