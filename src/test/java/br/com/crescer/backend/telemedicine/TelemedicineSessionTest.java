package br.com.crescer.backend.telemedicine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * A regra que segura o responsável na tela de espera vive na entidade (claude.md §8): a sala nasce
 * WAITING e o responsável só entra depois que o médico a abre (LIVE). Cobre as transições e o
 * "falhar fechado".
 */
class TelemedicineSessionTest {

  private static final Instant T1 = Instant.parse("2026-07-02T14:00:00Z");
  private static final Instant T2 = Instant.parse("2026-07-02T14:03:00Z");

  private TelemedicineSession newSession() {
    return new TelemedicineSession(new Clinic("Clínica"), null, "tc-room");
  }

  private User doctor() {
    return new User(
        new Clinic("Clínica"), "Dra. Marta", "marta@c.com", "hash", Set.of(Role.MEDICO));
  }

  @Test
  void startsInWaiting() {
    assertThat(newSession().getStatus()).isEqualTo(TelemedicineStatus.WAITING);
  }

  @Test
  void doctorEntryOpensTheRoom() {
    TelemedicineSession session = newSession();
    User host = doctor();

    session.start(host, T1);

    assertThat(session.getStatus()).isEqualTo(TelemedicineStatus.LIVE);
    assertThat(session.getHost()).isSameAs(host);
    assertThat(session.getStartedAt()).isEqualTo(T1);
    assertThat(session.getDoctorJoinedAt()).isEqualTo(T1);
  }

  @Test
  void guardianCannotJoinBeforeTheDoctor() {
    assertThatThrownBy(() -> newSession().guardianJoins(T1))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void guardianJoinsAfterTheDoctorOpensTheRoom() {
    TelemedicineSession session = newSession();
    session.start(doctor(), T1);

    session.guardianJoins(T2);

    assertThat(session.getGuardianJoinedAt()).isEqualTo(T2);
  }

  @Test
  void endedSessionDoesNotReopen() {
    TelemedicineSession session = newSession();
    session.end(T1);

    assertThat(session.getStatus()).isEqualTo(TelemedicineStatus.ENDED);
    assertThatThrownBy(() -> session.start(doctor(), T2)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void consentIsRecordedOnlyOnce() {
    TelemedicineSession session = newSession();

    session.recordConsent("termo-v1", T1);
    session.recordConsent("termo-v2", T2);

    assertThat(session.getGuardianConsentVersion()).isEqualTo("termo-v1");
    assertThat(session.getGuardianConsentAt()).isEqualTo(T1);
  }

  @Test
  void cancellingFromWaitingClosesTheRoom() {
    TelemedicineSession session = newSession();
    session.cancel();
    assertThat(session.getStatus()).isEqualTo(TelemedicineStatus.CANCELLED);
  }
}
