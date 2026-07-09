package br.com.crescer.backend.telemedicine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * O job de manutenção encerra as salas vencidas — as que passaram da janela de entrada ({@code
 * scheduledAt < agora − joinAfter}) e ninguém fechou. Camada de serviço, sem banco (Mockito).
 */
@ExtendWith(MockitoExtension.class)
class TelemedicineMaintenanceTest {

  private static final Instant NOW = Instant.parse("2026-07-09T12:00:00Z");

  @Mock private TelemedicineSessionRepository sessions;
  @Captor private ArgumentCaptor<Instant> thresholdCaptor;

  private TelemedicineMaintenance maintenance() {
    TelemedicineProperties props = new TelemedicineProperties(); // joinAfter padrão = 90min
    Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    return new TelemedicineMaintenance(sessions, props, clock);
  }

  @Test
  void endsEveryStaleRoomUsingTheJoinWindowThreshold() {
    TelemedicineSession first = mock(TelemedicineSession.class);
    TelemedicineSession second = mock(TelemedicineSession.class);
    when(sessions.findStaleOpenSessions(
            eq(List.of(TelemedicineStatus.WAITING, TelemedicineStatus.LIVE)),
            thresholdCaptor.capture()))
        .thenReturn(List.of(first, second));

    int closed = maintenance().expireStaleRooms();

    assertThat(closed).isEqualTo(2);
    verify(first).end(NOW);
    verify(second).end(NOW);
    // O limite é "agora menos a janela de entrada" (90min por padrão).
    assertThat(thresholdCaptor.getValue()).isEqualTo(NOW.minus(Duration.ofMinutes(90)));
  }

  @Test
  void doesNothingWhenThereAreNoStaleRooms() {
    when(sessions.findStaleOpenSessions(
            eq(List.of(TelemedicineStatus.WAITING, TelemedicineStatus.LIVE)),
            org.mockito.ArgumentMatchers.any()))
        .thenReturn(List.of());

    int closed = maintenance().expireStaleRooms();

    assertThat(closed).isZero();
  }
}
