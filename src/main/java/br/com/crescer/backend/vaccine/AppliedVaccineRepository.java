package br.com.crescer.backend.vaccine;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppliedVaccineRepository extends JpaRepository<AppliedVaccine, UUID> {

  /** Doses aplicadas de um paciente, mais recentes primeiro. Escopado por clínica (P-06). */
  @Query("select v from AppliedVaccine v where v.patient.id = :patientId order by v.appliedOn desc")
  List<AppliedVaccine> findByPatient(@Param("patientId") UUID patientId);

  /** Uma dose específica de um paciente, via JPQL para respeitar o filtro de tenant (anti-IDOR). */
  @Query("select v from AppliedVaccine v where v.id = :id and v.patient.id = :patientId")
  Optional<AppliedVaccine> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);

  boolean existsByPatientIdAndVaccineCodeAndDoseNumber(
      UUID patientId, String vaccineCode, int doseNumber);
}
