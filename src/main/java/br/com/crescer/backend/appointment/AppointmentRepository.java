package br.com.crescer.backend.appointment;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

  /** Agendamentos de um paciente, mais recentes primeiro. Escopado por clínica (P-06). */
  @Query(
      "select a from Appointment a join fetch a.patient left join fetch a.professional"
          + " left join fetch a.serviceType"
          + " where a.patient.id = :patientId order by a.scheduledAt desc")
  List<Appointment> findByPatient(@Param("patientId") UUID patientId);

  /** Agendamento específico de um paciente, via JPQL para respeitar o filtro de tenant. */
  @Query(
      "select a from Appointment a left join fetch a.professional left join fetch a.serviceType"
          + " where a.id = :id and a.patient.id = :patientId")
  Optional<Appointment> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);

  /** Agenda da clínica numa janela de tempo (o filtro de tenant limita à clínica atual). */
  @Query(
      "select a from Appointment a join fetch a.patient left join fetch a.professional"
          + " left join fetch a.serviceType"
          + " where a.scheduledAt between :from and :to order by a.scheduledAt")
  List<Appointment> findAgenda(@Param("from") Instant from, @Param("to") Instant to);

  /**
   * Agenda restrita aos pacientes vinculados a um médico (visão do MEDICO, P-06): só os
   * agendamentos de quem lhe pertence. O join com {@code PatientDoctorLink} é referenciado pelo
   * nome da entidade, sem acoplar pacotes.
   */
  @Query(
      "select a from Appointment a join fetch a.patient left join fetch a.professional"
          + " left join fetch a.serviceType"
          + " where a.scheduledAt between :from and :to"
          + " and exists (select 1 from PatientDoctorLink l"
          + " where l.patient = a.patient and l.doctor.id = :doctorId)"
          + " order by a.scheduledAt")
  List<Appointment> findAgendaForDoctor(
      @Param("from") Instant from, @Param("to") Instant to, @Param("doctorId") UUID doctorId);
}
