package br.com.crescer.backend.billing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Contas a receber da clínica. O filtro de tenant limita toda consulta à clínica atual (P-06). */
public interface ChargeRepository extends JpaRepository<Charge, UUID> {

  /** Busca por id via JPQL (respeita o filtro de tenant; cobrança de outra clínica vira 404). */
  @Query("select c from Charge c where c.id = :id")
  Optional<Charge> findScopedById(@Param("id") UUID id);

  /** Cobranças de uma situação, mais recentes primeiro — ex.: pendentes (a receber). */
  @Query(
      "select c from Charge c join fetch c.patient left join fetch c.serviceType"
          + " where c.status = :status order by c.createdAt desc")
  List<Charge> findByStatus(@Param("status") ChargeStatus status);

  /** Cobranças pagas numa janela de tempo (recebidos), da mais recente à mais antiga. */
  @Query(
      "select c from Charge c join fetch c.patient left join fetch c.serviceType"
          + " where c.status = br.com.crescer.backend.billing.ChargeStatus.PAID"
          + " and c.paidAt between :from and :to order by c.paidAt desc")
  List<Charge> findPaidBetween(@Param("from") Instant from, @Param("to") Instant to);

  /** Todas as cobranças de um paciente (visão do prontuário), mais recentes primeiro. */
  @Query(
      "select c from Charge c join fetch c.patient left join fetch c.serviceType"
          + " where c.patient.id = :patientId order by c.createdAt desc")
  List<Charge> findByPatient(@Param("patientId") UUID patientId);

  /** Já existe cobrança para este agendamento? Garante a idempotência da geração automática. */
  boolean existsByAppointmentId(UUID appointmentId);

  /** Total recebido (pago) na janela — para o painel. */
  @Query(
      "select coalesce(sum(c.amount), 0) from Charge c"
          + " where c.status = br.com.crescer.backend.billing.ChargeStatus.PAID"
          + " and c.paidAt between :from and :to")
  BigDecimal sumReceivedBetween(@Param("from") Instant from, @Param("to") Instant to);

  /** Quantidade de recebimentos na janela — para o ticket médio. */
  @Query(
      "select count(c) from Charge c"
          + " where c.status = br.com.crescer.backend.billing.ChargeStatus.PAID"
          + " and c.paidAt between :from and :to")
  long countReceivedBetween(@Param("from") Instant from, @Param("to") Instant to);

  /** Total pendente (a receber) da clínica, independentemente de período. */
  @Query(
      "select coalesce(sum(c.amount), 0) from Charge c"
          + " where c.status = br.com.crescer.backend.billing.ChargeStatus.PENDING")
  BigDecimal sumPending();
}
