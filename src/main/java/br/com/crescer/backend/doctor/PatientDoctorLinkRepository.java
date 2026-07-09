package br.com.crescer.backend.doctor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PatientDoctorLinkRepository extends JpaRepository<PatientDoctorLink, UUID> {

  /** Médicos de uma criança, com o usuário já carregado (evita N+1). Escopado por clínica. */
  @Query(
      "select l from PatientDoctorLink l join fetch l.doctor"
          + " where l.patient.id = :patientId order by l.assignedAt")
  List<PatientDoctorLink> findByPatient(@Param("patientId") UUID patientId);

  /** Vínculo específico, via JPQL para respeitar o filtro de tenant. */
  @Query(
      "select l from PatientDoctorLink l"
          + " where l.patient.id = :patientId and l.doctor.id = :doctorId")
  Optional<PatientDoctorLink> findScoped(
      @Param("patientId") UUID patientId, @Param("doctorId") UUID doctorId);

  /** Verdadeiro se o médico está vinculado ao paciente — base da autorização de acesso/agenda. */
  boolean existsByPatientIdAndDoctorId(UUID patientId, UUID doctorId);

  /** Quantidade de médicos do paciente — usada para impedir remover o último (invariante ≥1). */
  long countByPatientId(UUID patientId);
}
