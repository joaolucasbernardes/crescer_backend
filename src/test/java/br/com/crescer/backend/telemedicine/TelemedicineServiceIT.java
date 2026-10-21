package br.com.crescer.backend.telemedicine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.appointment.AppointmentRepository;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.telemedicine.dto.TelemedicineJoinResponse;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * A teleconsulta só é aberta pelo anfitrião — o médico responsável pela consulta ou um ADMIN — e só
 * numa consulta de telemedicina, dentro da janela de horário. Prova essas guardas.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class TelemedicineServiceIT {

  @Autowired private TestEntityManager em;
  @Autowired private AppointmentRepository appointments;
  @Autowired private TelemedicineSessionRepository sessions;
  @Autowired private UserRepository users;

  private TelemedicineService service;

  private UUID childA;
  private UUID hostId;
  private UUID otherDoctorId;
  private UUID adminId;
  private UUID teleNowId;
  private UUID inPersonId;
  private UUID teleFutureId;

  @BeforeEach
  void seed() {
    TelemedicineProperties props = new TelemedicineProperties();
    props.setServerUrl("wss://media.local");
    props.setApiKey("devkey");
    props.setApiSecret("0123456789abcdef0123456789abcdef");
    // O acesso ao paciente (vínculo, P-06) é coberto por PatientLinkEnforcementIT; aqui ele é
    // liberado para isolar as guardas de anfitrião, modalidade e janela.
    service =
        new TelemedicineService(
            appointments,
            mock(PatientAccessService.class),
            sessions,
            users,
            new TelemedicineTokenService(props),
            props);

    Clinic clinic = em.persist(new Clinic("Clínica"));
    Patient patient =
        em.persist(new Patient(clinic, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));

    User host = em.persist(new User(clinic, "Dra. Marta", "marta@c.com", "h", Set.of(Role.MEDICO)));
    User other = em.persist(new User(clinic, "Dr. João", "joao@c.com", "h", Set.of(Role.MEDICO)));
    User admin = em.persist(new User(clinic, "Admin", "admin@c.com", "h", Set.of(Role.ADMIN)));

    Instant now = Instant.now();
    Appointment teleNow = em.persist(tele(clinic, patient, host, now)); // dentro da janela
    em.persist(new TelemedicineSession(clinic, teleNow, "tc-now"));

    Appointment inPerson =
        em.persist(
            new Appointment(
                clinic, patient, now, "Presencial", AppointmentModality.IN_PERSON, host));

    Appointment teleFuture =
        em.persist(tele(clinic, patient, host, now.plus(2, ChronoUnit.DAYS))); // fora da janela
    em.persist(new TelemedicineSession(clinic, teleFuture, "tc-future"));

    em.flush();
    em.clear();

    childA = patient.getId();
    hostId = host.getId();
    otherDoctorId = other.getId();
    adminId = admin.getId();
    teleNowId = teleNow.getId();
    inPersonId = inPerson.getId();
    teleFutureId = teleFuture.getId();
  }

  private static Appointment tele(Clinic clinic, Patient patient, User professional, Instant at) {
    return new Appointment(
        clinic, patient, at, "Teleconsulta", AppointmentModality.TELEMEDICINE, professional);
  }

  @Test
  void assignedDoctorOpensTheRoom() {
    TelemedicineJoinResponse response = service.doctorJoin(childA, teleNowId, hostId);

    assertThat(response.token()).isNotBlank();
    assertThat(sessions.findByAppointmentId(teleNowId).orElseThrow().getStatus())
        .isEqualTo(TelemedicineStatus.LIVE);
  }

  @Test
  void adminCanOpenTheRoom() {
    assertThat(service.doctorJoin(childA, teleNowId, adminId).token()).isNotBlank();
  }

  @Test
  void anotherDoctorCannotOpenTheRoom() {
    assertThatThrownBy(() -> service.doctorJoin(childA, teleNowId, otherDoctorId))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void rejectsInPersonAppointment() {
    assertThatThrownBy(() -> service.doctorJoin(childA, inPersonId, hostId))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
  }

  @Test
  void rejectsJoinOutsideTheTimeWindow() {
    assertThatThrownBy(() -> service.doctorJoin(childA, teleFutureId, hostId))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.CONFLICT);
  }
}
