package br.com.crescer.backend.telemedicine;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Um paciente pode ter mais de uma teleconsulta LIVE ao mesmo tempo (salas abertas e não
 * encerradas). O carimbo de mensagem busca a sessão ao vivo do paciente: essa busca precisa
 * sobreviver a várias LIVE sem estourar {@code NonUniqueResultException} — era o que derrubava o
 * envio de mensagem. Roda no CI (Postgres via Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class TelemedicineSessionRepositoryIT {

  @Autowired private TestEntityManager em;
  @Autowired private TelemedicineSessionRepository sessions;

  @Test
  void findLiveByPatientReturnsTheMostRecentWhenSeveralAreLive() {
    Clinic clinic = em.persist(new Clinic("Clínica"));
    Patient patient =
        em.persist(new Patient(clinic, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));
    User doctor =
        em.persist(new User(clinic, "Dra. Marta", "marta@c.com", "hash", Set.of(Role.MEDICO)));

    TelemedicineSession older =
        liveSession(clinic, patient, doctor, "sala-1", "2026-07-06T09:00:00Z");
    TelemedicineSession newer =
        liveSession(clinic, patient, doctor, "sala-2", "2026-07-06T10:00:00Z");
    em.flush();
    em.clear();

    // Não estoura com 4+ LIVE e devolve a mais recente (a que a mensagem carimbaria).
    assertThat(sessions.findLiveByPatientOrdered(patient.getId())).hasSize(2);
    assertThat(sessions.findLiveByPatient(patient.getId()))
        .get()
        .extracting(TelemedicineSession::getId)
        .isEqualTo(newer.getId());
    assertThat(older.getId()).isNotEqualTo(newer.getId());
  }

  private TelemedicineSession liveSession(
      Clinic clinic, Patient patient, User doctor, String room, String startedAt) {
    Appointment appointment =
        em.persist(
            new Appointment(
                clinic,
                patient,
                Instant.parse(startedAt),
                "Teleconsulta",
                AppointmentModality.TELEMEDICINE,
                doctor));
    TelemedicineSession session = new TelemedicineSession(clinic, appointment, room);
    session.start(doctor, Instant.parse(startedAt));
    return em.persist(session);
  }
}
