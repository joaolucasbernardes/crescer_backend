package br.com.crescer.backend.growth;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MeasurementRepository extends JpaRepository<Measurement, UUID> {

  /** Série de um tipo de medida ao longo do tempo (dados da curva). Escopado por clínica (P-06). */
  @Query(
      "select m from Measurement m where m.patient.id = :patientId and m.type = :type"
          + " order by m.measuredOn")
  List<Measurement> findSeries(
      @Param("patientId") UUID patientId, @Param("type") MeasurementType type);

  /**
   * Uma medida específica de um paciente, via JPQL para respeitar o filtro de tenant. Casar pelo
   * paciente evita IDOR: não dá para editar/excluir a medida de outra criança trocando o id.
   */
  @Query("select m from Measurement m where m.id = :id and m.patient.id = :patientId")
  Optional<Measurement> findScoped(@Param("patientId") UUID patientId, @Param("id") UUID id);

  /** Todas as medidas de um paciente, mais recentes primeiro. Escopado por clínica. */
  @Query("select m from Measurement m where m.patient.id = :patientId order by m.measuredOn desc")
  List<Measurement> findByPatient(@Param("patientId") UUID patientId);
}
