package br.com.crescer.backend.allergy;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AllergyRepository extends JpaRepository<Allergy, UUID> {

  /** Alergias de um paciente, mais graves primeiro. Escopado por clínica (P-06). */
  @Query(
      "select a from Allergy a where a.patient.id = :patientId"
          + " order by a.severity desc, a.recordedOn desc")
  List<Allergy> findByPatient(@Param("patientId") UUID patientId);

  /** Alergia específica de um paciente, via JPQL para respeitar o filtro de tenant. */
  @Query("select a from Allergy a where a.id = :id and a.patient.id = :patientId")
  Optional<Allergy> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);
}
