package br.com.crescer.backend.billing;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Tabela de preços da clínica. O filtro de tenant limita toda consulta à clínica atual (P-06). */
public interface ServiceTypeRepository extends JpaRepository<ServiceType, UUID> {

  /** Todos os tipos da clínica, em ordem de nome — para a gestão da tabela de preços. */
  List<ServiceType> findAllByOrderByNameAsc();

  /** Só os ativos — alimenta o dropdown de agendamento. */
  List<ServiceType> findByActiveTrueOrderByNameAsc();

  /**
   * Busca por id via JPQL — ao contrário de {@code findById}, consultas JPQL respeitam o filtro de
   * tenant, garantindo o escopo por clínica (P-06). Item de outra clínica retorna vazio (404).
   */
  @Query("select s from ServiceType s where s.id = :id")
  Optional<ServiceType> findScopedById(@Param("id") UUID id);
}
