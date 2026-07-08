package br.com.crescer.backend.billing;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.appointment.Appointment;
import br.com.crescer.backend.appointment.AppointmentCompletedEvent;
import br.com.crescer.backend.appointment.AppointmentModality;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * Geração automática da cobrança ao concluir a consulta: com tipo de atendimento, nasce uma
 * cobrança pendente com o valor em snapshot; é idempotente (uma por agendamento); sem tipo, nada é
 * gerado. Roda no CI (Testcontainers).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class AppointmentChargeListenerIT {

  @Autowired private TestEntityManager em;
  @Autowired private ChargeRepository charges;

  private AppointmentChargeListener listener;

  @BeforeEach
  void init() {
    listener = new AppointmentChargeListener(charges);
  }

  @Test
  void completedAppointmentWithServiceTypeCreatesOnePendingCharge() {
    Clinic clinic = em.persist(new Clinic("Clínica"));
    Patient patient =
        em.persist(new Patient(clinic, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));
    ServiceType serviceType =
        em.persist(
            new ServiceType(
                clinic, "Consulta", null, new BigDecimal("200.00"), ServiceTypeKind.CONSULTATION));
    Appointment appointment =
        new Appointment(
            clinic, patient, Instant.now(), "Consulta", AppointmentModality.IN_PERSON, null);
    appointment.setServiceType(serviceType);
    em.persist(appointment);
    em.flush();

    // Duas vezes: a segunda não deve duplicar (idempotência).
    listener.onAppointmentCompleted(new AppointmentCompletedEvent(appointment));
    listener.onAppointmentCompleted(new AppointmentCompletedEvent(appointment));
    em.flush();

    List<Charge> created = charges.findByPatient(patient.getId());
    assertThat(created).hasSize(1);
    Charge charge = created.get(0);
    assertThat(charge.getStatus()).isEqualTo(ChargeStatus.PENDING);
    assertThat(charge.getAmount()).isEqualByComparingTo("200.00");
    assertThat(charge.getDescription()).isEqualTo("Consulta");
  }

  @Test
  void appointmentWithoutServiceTypeCreatesNoCharge() {
    Clinic clinic = em.persist(new Clinic("Clínica"));
    Patient patient =
        em.persist(new Patient(clinic, "Ana", LocalDate.of(2024, 3, 1), BiologicalSex.FEMALE));
    Appointment appointment =
        em.persist(
            new Appointment(
                clinic, patient, Instant.now(), "Consulta", AppointmentModality.IN_PERSON, null));
    em.flush();

    listener.onAppointmentCompleted(new AppointmentCompletedEvent(appointment));
    em.flush();

    assertThat(charges.findByPatient(patient.getId())).isEmpty();
  }
}
