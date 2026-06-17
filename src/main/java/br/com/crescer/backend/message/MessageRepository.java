package br.com.crescer.backend.message;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

  /** Mensagens de um paciente em ordem cronológica. Escopado por clínica (P-06). */
  @Query("select m from Message m where m.patient.id = :patientId order by m.createdAt")
  List<Message> findByPatient(@Param("patientId") UUID patientId);
}
