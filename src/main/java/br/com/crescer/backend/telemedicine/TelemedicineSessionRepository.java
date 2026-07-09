package br.com.crescer.backend.telemedicine;

import java.time.Instant;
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

  /**
   * Sessões ao vivo de um paciente, da mais recente para a mais antiga — para carimbar as mensagens
   * trocadas durante a teleconsulta. O esperado é uma só, mas nada impede várias consultas de
   * telemedicina do mesmo paciente ficarem LIVE ao mesmo tempo (ex.: sala aberta e não encerrada);
   * por isso a lista, evitando o {@code NonUniqueResultException} que derrubava o envio de
   * mensagem.
   */
  @Query(
      "select s from TelemedicineSession s"
          + " where s.appointment.patient.id = :patientId"
          + " and s.status = br.com.crescer.backend.telemedicine.TelemedicineStatus.LIVE"
          + " order by s.startedAt desc")
  List<TelemedicineSession> findLiveByPatientOrdered(@Param("patientId") UUID patientId);

  /** A teleconsulta ao vivo mais recente do paciente, se houver (a que uma mensagem carimba). */
  default Optional<TelemedicineSession> findLiveByPatient(UUID patientId) {
    return findLiveByPatientOrdered(patientId).stream().findFirst();
  }

  /**
   * Salas ainda abertas ({@code statuses}) cujo horário marcado já passou do limite ({@code
   * threshold} = agora − janela de entrada) — as vencidas que o job de manutenção encerra. Sem
   * escopo de tenant: roda em job de sistema, varrendo todas as clínicas de propósito.
   */
  @Query(
      "select s from TelemedicineSession s"
          + " where s.status in :statuses and s.appointment.scheduledAt < :threshold")
  List<TelemedicineSession> findStaleOpenSessions(
      @Param("statuses") Collection<TelemedicineStatus> statuses,
      @Param("threshold") Instant threshold);
}
