package br.com.crescer.backend.guardian;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GuardianPatientLinkRepository extends JpaRepository<GuardianPatientLink, UUID> {

  /** Vínculos de uma criança, com o responsável já carregado (evita N+1). Escopado por clínica. */
  @Query(
      "select l from GuardianPatientLink l join fetch l.guardian"
          + " where l.patient.id = :patientId order by l.consentGrantedAt")
  List<GuardianPatientLink> findByPatient(@Param("patientId") UUID patientId);

  /** Vínculo específico, via JPQL para respeitar o filtro de tenant. */
  @Query(
      "select l from GuardianPatientLink l"
          + " where l.patient.id = :patientId and l.guardian.id = :guardianId")
  Optional<GuardianPatientLink> findScoped(
      @Param("patientId") UUID patientId, @Param("guardianId") UUID guardianId);

  boolean existsByPatientIdAndGuardianId(UUID patientId, UUID guardianId);

  /**
   * Vínculos de um responsável, com a criança já carregada (evita N+1) — base da lista de filhos no
   * app da família. No fluxo do responsável o filtro de tenant não está ativo; o escopo aqui é o
   * próprio {@code guardianId}, que é a chave da autorização por vínculo (P-06).
   */
  @Query(
      "select l from GuardianPatientLink l join fetch l.patient"
          + " where l.guardian.id = :guardianId order by l.patient.fullName")
  List<GuardianPatientLink> findByGuardian(@Param("guardianId") UUID guardianId);
}
