package br.com.crescer.backend.consultation;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConsultationRepository extends JpaRepository<Consultation, UUID> {

  /** Linha do tempo do paciente: consultas mais recentes primeiro. Escopado por clínica. */
  @Query("select c from Consultation c where c.patient.id = :patientId order by c.occurredAt desc")
  Page<Consultation> findByPatient(@Param("patientId") UUID patientId, Pageable pageable);

  /** Consulta específica de um paciente, via JPQL para respeitar o filtro de tenant (P-06). */
  @Query("select c from Consultation c where c.id = :id and c.patient.id = :patientId")
  Optional<Consultation> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);
}
