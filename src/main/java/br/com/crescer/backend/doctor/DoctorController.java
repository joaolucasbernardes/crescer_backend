package br.com.crescer.backend.doctor;

import br.com.crescer.backend.doctor.dto.DoctorResponse;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Diretório de médicos da clínica, para os seletores da equipe (cadastro de paciente, painel de
 * médicos e dropdown da agenda). Leitura por toda a equipe; isolado por clínica (P-06).
 */
@RestController
@RequestMapping("/api/v1/doctors")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'SECRETARIA')")
public class DoctorController {

  private final PatientDoctorService service;

  public DoctorController(PatientDoctorService service) {
    this.service = service;
  }

  @GetMapping
  public List<DoctorResponse> list() {
    return service.listDoctors();
  }
}
