package br.com.crescer.backend.patient;

import java.util.List;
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
   * (P-06). Buscar o paciente de outra clínica retorna vazio (vira 404, não vazamento). Pacientes
   * arquivados ficam de fora: para a operação do dia a dia, eles não existem.
   */
  @Query("select p from Patient p where p.id = :id and p.archivedAt is null")
  Optional<Patient> findScopedById(@Param("id") UUID id);

  /**
   * Listagem paginada dos pacientes ativos; o filtro de tenant limita ao escopo da clínica atual.
   */
  @Query("select p from Patient p where p.archivedAt is null")
  Page<Patient> findAllScoped(Pageable pageable);

  /**
   * Busca por id restrita aos pacientes vinculados a um médico — visão do MEDICO (P-06): ele só
   * enxerga quem lhe pertence. Paciente de outro médico retorna vazio (vira 404, não vazamento). O
   * join com {@code PatientDoctorLink} é referenciado pelo nome da entidade, sem acoplar pacotes.
   */
  @Query(
      "select p from Patient p join PatientDoctorLink l on l.patient = p"
          + " where p.id = :id and l.doctor.id = :doctorId and p.archivedAt is null")
  Optional<Patient> findScopedByIdForDoctor(@Param("id") UUID id, @Param("doctorId") UUID doctorId);

  /**
   * Busca por id restrita às crianças vinculadas à conta do responsável (app da família). O token
   * do responsável não carrega clínica, então o filtro de tenant fica inativo: o escopo aqui é o
   * vínculo, e conta desativada não alcança nada (falha fechada).
   */
  @Query(
      "select p from Patient p join GuardianPatientLink l on l.patient = p"
          + " join GuardianAccount a on a.guardian = l.guardian"
          + " where p.id = :id and a.id = :accountId and a.enabled = true"
          + " and p.archivedAt is null")
  Optional<Patient> findByIdForGuardianAccount(
      @Param("id") UUID id, @Param("accountId") UUID accountId);

  /** Listagem paginada dos pacientes ativos vinculados a um médico (visão do MEDICO). */
  @Query(
      "select p from Patient p join PatientDoctorLink l on l.patient = p"
          + " where l.doctor.id = :doctorId and p.archivedAt is null")
  Page<Patient> findAllScopedForDoctor(@Param("doctorId") UUID doctorId, Pageable pageable);

  /**
   * Busca por id incluindo arquivados — usada só pelo fluxo administrativo de arquivar/restaurar,
   * que precisa enxergar o paciente independentemente do estado. Continua escopada por clínica.
   */
  @Query("select p from Patient p where p.id = :id")
  Optional<Patient> findAnyScopedById(@Param("id") UUID id);

  /**
   * Listagem paginada dos pacientes arquivados (visão administrativa), do mais recente ao antigo.
   */
  @Query("select p from Patient p where p.archivedAt is not null order by p.archivedAt desc")
  Page<Patient> findAllArchivedScoped(Pageable pageable);

  /**
   * Todos os pacientes ativos — usado pelo job de lembretes, que roda sem tenant (varre todas as
   * clínicas de propósito). Fora desse job de sistema, prefira as variantes escopadas por clínica.
   */
  @Query("select p from Patient p where p.archivedAt is null")
  List<Patient> findAllActive();
}
