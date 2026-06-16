package br.com.crescer.backend.patient;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

  /**
   * Busca por id via JPQL — ao contrário de {@code findById} ({@code EntityManager.find}),
   * consultas JPQL respeitam o filtro de tenant do Hibernate, garantindo o escopo por clínica
   * (P-06). Buscar o paciente de outra clínica retorna vazio (vira 404, não vazamento).
   */
  @Query("select p from Patient p where p.id = :id")
  Optional<Patient> findScopedById(@Param("id") UUID id);

  /** Listagem paginada; o filtro de tenant limita ao escopo da clínica atual. */
  @Query("select p from Patient p")
  Page<Patient> findAllScoped(Pageable pageable);
}
