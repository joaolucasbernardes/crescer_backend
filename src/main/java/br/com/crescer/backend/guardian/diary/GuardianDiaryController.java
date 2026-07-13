package br.com.crescer.backend.guardian.diary;

import br.com.crescer.backend.diary.dto.DailyRecordResponse;
import br.com.crescer.backend.guardian.diary.dto.CreateDailyRecordRequest;
import br.com.crescer.backend.security.CurrentActor;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Diário de casa (RN-15): o responsável registra e consulta o que registrou da própria criança. */
@RestController
@RequestMapping("/api/v1/guardian/children/{patientId}/diary")
@PreAuthorize("hasRole('RESPONSAVEL')")
public class GuardianDiaryController {

  private final GuardianDiaryService service;

  public GuardianDiaryController(GuardianDiaryService service) {
    this.service = service;
  }

  @GetMapping
  public List<DailyRecordResponse> list(@PathVariable UUID patientId) {
    return service.list(currentAccountId(), patientId);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public DailyRecordResponse create(
      @PathVariable UUID patientId, @Valid @RequestBody CreateDailyRecordRequest request) {
    return service.create(currentAccountId(), patientId, request);
  }

  private static UUID currentAccountId() {
    return CurrentActor.id()
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
  }
}
