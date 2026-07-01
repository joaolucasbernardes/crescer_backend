package br.com.crescer.backend.vaccine.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VaccineCatalogRepository extends JpaRepository<VaccineCatalogEntry, UUID> {

  /** Catálogo da clínica atual, em ordem alfabética (o filtro de tenant limita à clínica). */
  @Query("select v from VaccineCatalogEntry v order by v.name asc")
  List<VaccineCatalogEntry> findAllScoped();

  /** Item específico, via JPQL para respeitar o filtro de tenant. */
  @Query("select v from VaccineCatalogEntry v where v.id = :id")
  Optional<VaccineCatalogEntry> findScopedById(@Param("id") UUID id);

  /** Há outra vacina com este código na clínica atual? (unicidade do código). */
  @Query("select (count(v) > 0) from VaccineCatalogEntry v where v.code = :code")
  boolean existsByCodeScoped(@Param("code") String code);

  /** Idem, ignorando o próprio item (unicidade na edição). */
  @Query("select (count(v) > 0) from VaccineCatalogEntry v where v.code = :code and v.id <> :id")
  boolean existsByCodeExcluding(@Param("code") String code, @Param("id") UUID id);

  /** Quantos itens uma clínica tem — usado pelo seeder (fora de contexto de tenant). */
  @Query("select count(v) from VaccineCatalogEntry v where v.clinic.id = :clinicId")
  long countForClinic(@Param("clinicId") UUID clinicId);
}
