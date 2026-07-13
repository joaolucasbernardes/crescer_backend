package br.com.crescer.backend.diary;

import br.com.crescer.backend.diary.dto.DailyRecordResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Diário de casa no painel do médico. Conteúdo clínico relatado pela família: fora do alcance da
 * secretária (RN-18), como o restante do prontuário.
 */
@RestController
@RequestMapping("/api/v1/patients/{patientId}/diary")
@PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
public class DiaryController {

  private final DiaryService service;

  public DiaryController(DiaryService service) {
    this.service = service;
  }

  @GetMapping
  public List<DailyRecordResponse> list(@PathVariable UUID patientId) {
    return service.list(patientId);
  }

  @PostMapping("/{recordId}/review")
  public DailyRecordResponse review(@PathVariable UUID patientId, @PathVariable UUID recordId) {
    return service.review(patientId, recordId);
  }
}
