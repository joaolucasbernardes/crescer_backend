package br.com.crescer.backend.doctor;

import br.com.crescer.backend.doctor.dto.LinkDoctorRequest;
import br.com.crescer.backend.doctor.dto.PatientDoctorResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Médicos responsáveis por um paciente. Aninhado sob o paciente; toda a equipe (admin, secretária,
 * médico) pode vincular/desvincular, respeitando o acesso ao paciente por papel (P-06).
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/doctors")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class PatientDoctorController {

  private final PatientDoctorService service;

  public PatientDoctorController(PatientDoctorService service) {
    this.service = service;
  }

  @GetMapping
  public List<PatientDoctorResponse> list(@PathVariable UUID patientId) {
    return service.listByPatient(patientId);
  }

  @PostMapping
  public ResponseEntity<PatientDoctorResponse> link(
      @PathVariable UUID patientId, @Valid @RequestBody LinkDoctorRequest request) {
    PatientDoctorResponse created = service.link(patientId, request.doctorId());
    return ResponseEntity.created(
            URI.create("/api/v1/patients/" + patientId + "/doctors/" + created.doctorId()))
        .body(created);
  }

  @DeleteMapping("/{doctorId}")
  public ResponseEntity<Void> unlink(@PathVariable UUID patientId, @PathVariable UUID doctorId) {
    service.unlink(patientId, doctorId);
    return ResponseEntity.noContent().build();
  }
}
