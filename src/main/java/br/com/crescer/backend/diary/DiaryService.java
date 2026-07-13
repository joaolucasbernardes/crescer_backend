package br.com.crescer.backend.diary;

import br.com.crescer.backend.diary.dto.DailyRecordResponse;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Diário de casa visto pelo consultório (RN-15): o médico lê o que a família registrou e carimba a
 * revisão — o dado continua atribuído ao responsável, nunca vira registro do médico. Escopado por
 * clínica e pelo vínculo médico↔paciente (P-06).
 */
@Service
public class DiaryService {

  private final DailyRecordRepository records;
  private final PatientAccessService patientAccess;
  private final UserRepository users;

  public DiaryService(
      DailyRecordRepository records, PatientAccessService patientAccess, UserRepository users) {
    this.records = records;
    this.patientAccess = patientAccess;
    this.users = users;
  }

  @Transactional(readOnly = true)
  public List<DailyRecordResponse> list(UUID patientId) {
    patientAccess.requireAccessible(patientId);
    return records.findByPatient(patientId).stream().map(DiaryMapper::toResponse).toList();
  }

  /** Marca o registro como revisado pelo médico atual (RN-15). */
  @Transactional
  public DailyRecordResponse review(UUID patientId, UUID recordId) {
    patientAccess.requireAccessible(patientId);
    DailyRecord record =
        records
            .findScoped(patientId, recordId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Registro não encontrado."));
    UUID reviewerId =
        CurrentActor.id()
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
    User reviewer =
        users
            .findById(reviewerId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Sessão inválida."));
    record.review(reviewer);
    return DiaryMapper.toResponse(record);
  }
}
