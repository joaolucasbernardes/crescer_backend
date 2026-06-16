package br.com.crescer.backend.evolution;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EvolutionAddendumRepository extends JpaRepository<EvolutionAddendum, UUID> {

  /** Adendos de uma evolução, em ordem cronológica. Escopado por clínica (P-06). */
  @Query(
      "select a from EvolutionAddendum a where a.evolution.id = :evolutionId order by a.createdAt")
  List<EvolutionAddendum> findByEvolution(@Param("evolutionId") UUID evolutionId);
}
