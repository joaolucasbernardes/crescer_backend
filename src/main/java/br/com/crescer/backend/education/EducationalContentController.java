package br.com.crescer.backend.education;

import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Conteúdo educativo adequado à idade atual da criança (RN da Fase 4). Aninhado sob o paciente para
 * resolver a idade; o conteúdo em si é editorial e não traz dado clínico.
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/educational-content")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class EducationalContentController {

  private final EducationalContentCatalog catalog;
  private final PatientAccessService patientAccess;
  private final Clock clock;

  public EducationalContentController(
      EducationalContentCatalog catalog, PatientAccessService patientAccess, Clock clock) {
    this.catalog = catalog;
    this.patientAccess = patientAccess;
    this.clock = clock;
  }

  @GetMapping
  @Transactional(readOnly = true)
  public List<EducationalContent> forPatient(@PathVariable UUID patientId) {
    // A idade revela a data de nascimento: só para quem alcança o paciente (P-06).
    Patient patient = patientAccess.requireAccessible(patientId);
    int ageDays = (int) ChronoUnit.DAYS.between(patient.getBirthDate(), LocalDate.now(clock));
    return catalog.forAge(ageDays);
  }
}
