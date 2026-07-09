package br.com.crescer.backend.growth;

import br.com.crescer.backend.growth.dto.CreateMeasurementRequest;
import br.com.crescer.backend.growth.dto.GrowthCurveResponse;
import br.com.crescer.backend.growth.dto.MeasurementResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Medidas e curvas de crescimento de um paciente. Conteúdo clínico: só o corpo clínico
 * (médico/admin) acessa — a secretaria não vê crescimento. Isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/measurements")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class MeasurementController {

  private final MeasurementService service;

  public MeasurementController(MeasurementService service) {
    this.service = service;
  }

  @PostMapping
  public ResponseEntity<MeasurementResponse> create(
      @PathVariable UUID patientId, @Valid @RequestBody CreateMeasurementRequest request) {
    MeasurementResponse created = service.create(patientId, request);
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/measurements/" + created.id()))
        .body(created);
  }

  /** Lista as medidas; com {@code type}, devolve a série daquele indicador (dados da curva). */
  @GetMapping
  public List<MeasurementResponse> list(
      @PathVariable UUID patientId, @RequestParam(required = false) MeasurementType type) {
    return type == null ? service.list(patientId) : service.series(patientId, type);
  }

  /** Curva de referência da OMS (linhas de percentil) para o indicador, no sexo do paciente. */
  @GetMapping("/reference")
  public GrowthCurveResponse reference(
      @PathVariable UUID patientId, @RequestParam MeasurementType type) {
    return service.referenceCurve(patientId, type);
  }

  /** Corrige uma medida lançada com erro; recalcula idade e curva. */
  @PutMapping("/{measurementId}")
  public MeasurementResponse update(
      @PathVariable UUID patientId,
      @PathVariable UUID measurementId,
      @Valid @RequestBody CreateMeasurementRequest request) {
    return service.update(patientId, measurementId, request);
  }

  /** Remove uma medida lançada por engano. */
  @DeleteMapping("/{measurementId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable UUID patientId, @PathVariable UUID measurementId) {
    service.delete(patientId, measurementId);
  }
}
