package br.com.crescer.backend.triage;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentTriageRepository extends JpaRepository<AppointmentTriage, UUID> {

  /** Triagem de um agendamento do paciente, com autor carregado (via JPQL: respeita o tenant). */
  @Query(
      "select t from AppointmentTriage t join fetch t.guardian"
          + " where t.appointment.id = :appointmentId and t.appointment.patient.id = :patientId")
  Optional<AppointmentTriage> findScoped(
      @Param("patientId") UUID patientId, @Param("appointmentId") UUID appointmentId);
}
