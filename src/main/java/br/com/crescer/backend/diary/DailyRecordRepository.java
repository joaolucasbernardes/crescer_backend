package br.com.crescer.backend.diary;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailyRecordRepository extends JpaRepository<DailyRecord, UUID> {

  /**
   * Diário do paciente, mais recente primeiro, com autor e revisor carregados (sem N+1). No painel
   * do médico o filtro de tenant limita à clínica; no app da família o vínculo já foi exigido.
   */
  @Query(
      "select r from DailyRecord r join fetch r.guardian left join fetch r.reviewedBy"
          + " where r.patient.id = :patientId order by r.recordedAt desc")
  List<DailyRecord> findByPatient(@Param("patientId") UUID patientId);

  /** Registro específico de um paciente, via JPQL para respeitar o filtro de tenant. */
  @Query("select r from DailyRecord r where r.id = :id and r.patient.id = :patientId")
  Optional<DailyRecord> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);
}
