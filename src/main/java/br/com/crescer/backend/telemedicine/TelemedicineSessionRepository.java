package br.com.crescer.backend.telemedicine;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TelemedicineSessionRepository extends JpaRepository<TelemedicineSession, UUID> {

  /** Sessão de um agendamento, via JPQL para respeitar o filtro de tenant no fluxo do médico. */
  @Query("select s from TelemedicineSession s where s.appointment.id = :appointmentId")
  Optional<TelemedicineSession> findByAppointmentId(@Param("appointmentId") UUID appointmentId);

  /**
   * Sessões de um conjunto de agendamentos — usado para anexar a situação da sala às listagens de
   * agenda sem incorrer em N+1.
   */
  @Query("select s from TelemedicineSession s where s.appointment.id in :appointmentIds")
  List<TelemedicineSession> findByAppointmentIds(
      @Param("appointmentIds") Collection<UUID> appointmentIds);
}
