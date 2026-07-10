package br.com.crescer.backend.reminder;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração dos lembretes proativos (RN-09). O job varre diariamente as consultas próximas e as
 * vacinas atrasadas e avisa os responsáveis. As janelas de deduplicação evitam repetir o mesmo
 * aviso todo dia. O fuso serve para calcular os limites de "amanhã"/"hoje" na hora local da
 * família.
 */
@ConfigurationProperties(prefix = "crescer.reminder")
public class ReminderProperties {

  /** Liga/desliga o disparo de lembretes (útil em ambientes onde não se quer notificar). */
  private boolean enabled = true;

  /** Fuso para os limites de dia (América/São Paulo por padrão — hospedagem no Brasil, LGPD). */
  private String zone = "America/Sao_Paulo";

  /** Janela sem repetir o lembrete da mesma consulta ao mesmo responsável. */
  private Duration appointmentDedupTtl = Duration.ofDays(2);

  /** Janela sem repetir o lembrete de vacina atrasada da mesma criança ao mesmo responsável. */
  private Duration vaccineDedupTtl = Duration.ofDays(7);

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getZone() {
    return zone;
  }

  public void setZone(String zone) {
    this.zone = zone;
  }

  public Duration getAppointmentDedupTtl() {
    return appointmentDedupTtl;
  }

  public void setAppointmentDedupTtl(Duration appointmentDedupTtl) {
    this.appointmentDedupTtl = appointmentDedupTtl;
  }

  public Duration getVaccineDedupTtl() {
    return vaccineDedupTtl;
  }

  public void setVaccineDedupTtl(Duration vaccineDedupTtl) {
    this.vaccineDedupTtl = vaccineDedupTtl;
  }
}
