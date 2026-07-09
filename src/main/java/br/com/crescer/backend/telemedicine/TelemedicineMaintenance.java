package br.com.crescer.backend.telemedicine;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manutenção das salas de teleconsulta fora do ciclo da requisição (Seção 11). Uma sala nasce
 * {@code WAITING} e só é encerrada quando o médico clica em encerrar; se ninguém entra ou ninguém
 * encerra, ela ficaria aberta para sempre. Este job fecha ({@code end}) as salas que passaram da
 * janela de entrada — as {@code WAITING}/{@code LIVE} cujo horário marcado já ficou além de {@code
 * joinAfter}.
 *
 * <p>Roda sem tenant (job de sistema), então o filtro por clínica não se aplica e a varredura é
 * global — de propósito. A transição {@code end} falha fechado em sala já encerrada (P-07).
 */
@Component
public class TelemedicineMaintenance {

  private static final Logger LOG = LoggerFactory.getLogger(TelemedicineMaintenance.class);

  /** Estados de sala ainda "abertos" que o job pode encerrar ao vencer a janela. */
  private static final List<TelemedicineStatus> OPEN_STATUSES =
      List.of(TelemedicineStatus.WAITING, TelemedicineStatus.LIVE);

  private final TelemedicineSessionRepository sessions;
  private final TelemedicineProperties props;
  private final Clock clock;

  public TelemedicineMaintenance(
      TelemedicineSessionRepository sessions, TelemedicineProperties props, Clock clock) {
    this.sessions = sessions;
    this.props = props;
    this.clock = clock;
  }

  /**
   * Encerra as salas vencidas e devolve quantas foram fechadas. O intervalo é configurável ({@code
   * crescer.telemedicine.maintenance-interval}); o {@code initialDelay} evita rodar no meio do
   * boot.
   */
  @Scheduled(
      fixedDelayString = "${crescer.telemedicine.maintenance-interval:PT10M}",
      initialDelayString = "PT1M")
  @Transactional
  public int expireStaleRooms() {
    Instant now = Instant.now(clock);
    Instant threshold = now.minus(props.getJoinAfter());
    List<TelemedicineSession> stale = sessions.findStaleOpenSessions(OPEN_STATUSES, threshold);
    stale.forEach(session -> session.end(now));
    int closed = stale.size();
    if (!stale.isEmpty()) {
      LOG.info("Teleconsulta: {} sala(s) vencida(s) encerrada(s) automaticamente.", closed);
    }
    return closed;
  }
}
