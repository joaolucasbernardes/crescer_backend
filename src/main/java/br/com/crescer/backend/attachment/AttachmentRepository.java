package br.com.crescer.backend.attachment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

  /** Anexos de um paciente, mais recentes primeiro. Escopado por clínica (P-06). */
  @Query("select a from Attachment a where a.patient.id = :patientId order by a.createdAt desc")
  List<Attachment> findByPatient(@Param("patientId") UUID patientId);

  /** Anexo específico de um paciente, via JPQL para respeitar o filtro de tenant. */
  @Query("select a from Attachment a where a.id = :id and a.patient.id = :patientId")
  Optional<Attachment> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);
}
