package br.com.crescer.backend.milestone;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AchievedMilestoneRepository extends JpaRepository<AchievedMilestone, UUID> {

  /** Marcos atingidos por um paciente. Escopado por clínica (P-06). */
  @Query("select m from AchievedMilestone m where m.patient.id = :patientId order by m.achievedOn")
  List<AchievedMilestone> findByPatient(@Param("patientId") UUID patientId);

  boolean existsByPatientIdAndMilestoneCode(UUID patientId, String milestoneCode);
}
