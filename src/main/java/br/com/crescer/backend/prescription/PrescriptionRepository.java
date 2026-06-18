package br.com.crescer.backend.prescription;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrescriptionRepository extends JpaRepository<Prescription, UUID> {

  /** Prescrições de um paciente com seus itens, mais recentes primeiro. Escopado por clínica. */
  @Query(
      "select distinct p from Prescription p left join fetch p.items"
          + " where p.patient.id = :patientId order by p.createdAt desc")
  List<Prescription> findByPatient(@Param("patientId") UUID patientId);

  /** Prescrição específica de um paciente com itens, via JPQL para respeitar o filtro de tenant. */
  @Query(
      "select p from Prescription p left join fetch p.items"
          + " where p.id = :id and p.patient.id = :patientId")
  Optional<Prescription> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);
}
