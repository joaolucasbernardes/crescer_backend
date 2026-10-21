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

  // Trechos comuns às consultas: a visão da gestão e a do médico diferem só no filtro de vínculo.
  String LIST = "select c from Charge c join fetch c.patient left join fetch c.serviceType";
  String SUM = "select coalesce(sum(c.amount), 0) from Charge c";
  String PAID_BETWEEN =
      " where c.status = br.com.crescer.backend.billing.ChargeStatus.PAID"
          + " and c.paidAt between :from and :to";
  String FROM = "from";

  // Visão do MEDICO (P-06): só cobranças de pacientes vinculados a ele. Subconsulta em vez de join
  // para os totais nunca contarem a mesma cobrança duas vezes.
  String LINKED_TO_DOCTOR =
      " and exists (select 1 from PatientDoctorLink l"
          + " where l.patient = c.patient and l.doctor.id = :doctorId)";
  String DOCTOR_ID = "doctorId";

  /** Busca por id via JPQL (respeita o filtro de tenant; cobrança de outra clínica vira 404). */
  @Query("select c from Charge c where c.id = :id")
  Optional<Charge> findScopedById(@Param("id") UUID id);

  /** Cobranças de uma situação, mais recentes primeiro — ex.: pendentes (a receber). */
  @Query(LIST + " where c.status = :status order by c.createdAt desc")
  List<Charge> findByStatus(@Param("status") ChargeStatus status);

  /** {@link #findByStatus} restrito aos pacientes vinculados ao médico. */
  @Query(LIST + " where c.status = :status" + LINKED_TO_DOCTOR + " order by c.createdAt desc")
  List<Charge> findByStatusForDoctor(
      @Param("status") ChargeStatus status, @Param(DOCTOR_ID) UUID doctorId);

  /** Cobranças pagas numa janela de tempo (recebidos), da mais recente à mais antiga. */
  @Query(LIST + PAID_BETWEEN + " order by c.paidAt desc")
  List<Charge> findPaidBetween(@Param(FROM) Instant from, @Param("to") Instant to);

  /** {@link #findPaidBetween} restrito aos pacientes vinculados ao médico. */
  @Query(LIST + PAID_BETWEEN + LINKED_TO_DOCTOR + " order by c.paidAt desc")
  List<Charge> findPaidBetweenForDoctor(
      @Param(FROM) Instant from, @Param("to") Instant to, @Param(DOCTOR_ID) UUID doctorId);

  /** Todas as cobranças de um paciente (visão do prontuário), mais recentes primeiro. */
  @Query(LIST + " where c.patient.id = :patientId order by c.createdAt desc")
  List<Charge> findByPatient(@Param("patientId") UUID patientId);

  /** Já existe cobrança para este agendamento? Garante a idempotência da geração automática. */
  boolean existsByAppointmentId(UUID appointmentId);

  /** Total recebido (pago) na janela — para o painel. */
  @Query(SUM + PAID_BETWEEN)
  BigDecimal sumReceivedBetween(@Param(FROM) Instant from, @Param("to") Instant to);

  /** {@link #sumReceivedBetween} restrito aos pacientes vinculados ao médico. */
  @Query(SUM + PAID_BETWEEN + LINKED_TO_DOCTOR)
  BigDecimal sumReceivedBetweenForDoctor(
      @Param(FROM) Instant from, @Param("to") Instant to, @Param(DOCTOR_ID) UUID doctorId);

  /** Quantidade de recebimentos na janela — para o ticket médio. */
  @Query("select count(c) from Charge c" + PAID_BETWEEN)
  long countReceivedBetween(@Param(FROM) Instant from, @Param("to") Instant to);

  /** {@link #countReceivedBetween} restrito aos pacientes vinculados ao médico. */
  @Query("select count(c) from Charge c" + PAID_BETWEEN + LINKED_TO_DOCTOR)
  long countReceivedBetweenForDoctor(
      @Param(FROM) Instant from, @Param("to") Instant to, @Param(DOCTOR_ID) UUID doctorId);

  /** Total pendente (a receber) da clínica, independentemente de período. */
  @Query(SUM + " where c.status = br.com.crescer.backend.billing.ChargeStatus.PENDING")
  BigDecimal sumPending();

  /** {@link #sumPending} restrito aos pacientes vinculados ao médico. */
  @Query(
      SUM
          + " where c.status = br.com.crescer.backend.billing.ChargeStatus.PENDING"
          + LINKED_TO_DOCTOR)
  BigDecimal sumPendingForDoctor(@Param(DOCTOR_ID) UUID doctorId);
}
