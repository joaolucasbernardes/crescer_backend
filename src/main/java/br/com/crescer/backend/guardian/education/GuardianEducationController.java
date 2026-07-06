package br.com.crescer.backend.guardian.education;

import br.com.crescer.backend.education.EducationalContent;
import br.com.crescer.backend.education.EducationalContentCatalog;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.security.CurrentActor;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Conteúdo educativo por idade para o app da família — a "home" da criança. É o mesmo catálogo
 * editorial do painel do médico, aqui autorizado por vínculo (P-06/RN-16): o responsável só resolve
 * a idade da própria criança. Não expõe dado clínico.
 */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/educational-content")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianEducationController {

  private final GuardianAccessGuard guard;
  private final EducationalContentCatalog catalog;
  private final PatientRepository patients;
  private final Clock clock;

  public GuardianEducationController(
      GuardianAccessGuard guard,
      EducationalContentCatalog catalog,
      PatientRepository patients,
      Clock clock) {
    this.guard = guard;
    this.catalog = catalog;
    this.patients = patients;
    this.clock = clock;
  }

  @GetMapping
  @Transactional(readOnly = true)
  public List<EducationalContent> forChild(@PathVariable UUID patientId) {
    guard.requireLinkedPatient(currentAccountId(), patientId);
    Patient patient =
        patients
            .findScopedById(patientId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Criança não encontrada."));
    int ageDays = (int) ChronoUnit.DAYS.between(patient.getBirthDate(), LocalDate.now(clock));
    return catalog.forAge(ageDays);
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
