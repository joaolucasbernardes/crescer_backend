package br.com.crescer.backend.evolution;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvolutionRepository extends JpaRepository<Evolution, UUID> {

  /** Evoluções de uma consulta, mais antigas primeiro. Escopado por clínica (P-06). */
  @Query("select e from Evolution e where e.consultation.id = :consultationId order by e.createdAt")
  List<Evolution> findByConsultation(@Param("consultationId") UUID consultationId);

  /** Evolução específica de uma consulta, via JPQL para respeitar o filtro de tenant. */
  @Query("select e from Evolution e where e.id = :id and e.consultation.id = :consultationId")
  Optional<Evolution> findScoped(
      @Param("consultationId") UUID consultationId, @Param("id") UUID id);
}
