package br.com.crescer.backend.guardian;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuardianRepository extends JpaRepository<Guardian, UUID> {

  /** Busca por id via JPQL para respeitar o filtro de tenant do Hibernate (escopo por clínica). */
  @Query("select g from Guardian g where g.id = :id")
  Optional<Guardian> findScopedById(@Param("id") UUID id);

  /** Listagem paginada limitada ao escopo da clínica atual. */
  @Query("select g from Guardian g")
  Page<Guardian> findAllScoped(Pageable pageable);
}
