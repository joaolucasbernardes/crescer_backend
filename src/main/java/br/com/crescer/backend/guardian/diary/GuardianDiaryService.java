package br.com.crescer.backend.guardian.diary;

import br.com.crescer.backend.diary.DailyRecord;
import br.com.crescer.backend.diary.DailyRecordRepository;
import br.com.crescer.backend.diary.DailyRecordType;
import br.com.crescer.backend.diary.DiaryMapper;
import br.com.crescer.backend.diary.dto.DailyRecordResponse;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.guardian.GuardianRepository;
import br.com.crescer.backend.guardian.auth.GuardianAccessGuard;
import br.com.crescer.backend.guardian.diary.dto.CreateDailyRecordRequest;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Diário de casa no app da família (RN-15): o responsável registra e relê o que registrou; o dado
 * entra no prontuário como "informado pelo responsável". Autorização por vínculo, sempre checada no
 * {@link GuardianAccessGuard} antes de qualquer dado (P-06/IDOR).
 */
@Service
public class GuardianDiaryService {

  /** Faixas de sanidade por tipo (protegem contra erro de digitação, não são diagnóstico). */
  private static final Map<DailyRecordType, double[]> VALUE_RANGE =
      Map.of(
          DailyRecordType.WEIGHT, new double[] {0.3, 120},
          DailyRecordType.FEVER, new double[] {34, 43},
          DailyRecordType.SLEEP, new double[] {0, 24});

  private final DailyRecordRepository records;
  private final PatientRepository patients;
  private final GuardianRepository guardians;
  private final GuardianAccessGuard guard;

  public GuardianDiaryService(
      DailyRecordRepository records,
      PatientRepository patients,
      GuardianRepository guardians,
      GuardianAccessGuard guard) {
    this.records = records;
    this.patients = patients;
    this.guardians = guardians;
    this.guard = guard;
  }

  @Transactional
  public DailyRecordResponse create(UUID accountId, UUID patientId, CreateDailyRecordRequest req) {
    UUID guardianId = guard.requireLinkedGuardian(accountId, patientId);
    validateValue(req.type(), req.value());
    if (requiresNote(req.type()) && (req.note() == null || req.note().isBlank())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Descreva o que você observou.");
    }
    Patient patient = patients.findById(patientId).orElseThrow(GuardianDiaryService::notFound);
    Guardian author = guardians.findById(guardianId).orElseThrow(GuardianDiaryService::notFound);
    DailyRecord record =
        new DailyRecord(patient, author, req.type(), req.value(), req.note(), req.recordedAt());
    return DiaryMapper.toResponse(records.save(record));
  }

  @Transactional(readOnly = true)
  public List<DailyRecordResponse> list(UUID accountId, UUID patientId) {
    guard.requireLinkedPatient(accountId, patientId);
    return records.findByPatient(patientId).stream().map(DiaryMapper::toResponse).toList();
  }

  /** Peso/temperatura/sono exigem valor dentro da faixa de sanidade; os demais não levam valor. */
  private static void validateValue(DailyRecordType type, BigDecimal value) {
    double[] range = VALUE_RANGE.get(type);
    if (range == null) {
      if (value != null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Este tipo de registro não leva valor numérico.");
      }
      return;
    }
    if (value == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe o valor do registro.");
    }
    double v = value.doubleValue();
    if (v < range[0] || v > range[1]) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Valor fora da faixa esperada. Confira o que foi digitado.");
    }
  }

  /** Sintoma/alimentação/fralda/anotação são relato em texto: sem nota, não dizem nada. */
  private static boolean requiresNote(DailyRecordType type) {
    return !VALUE_RANGE.containsKey(type);
  }

  private static ResponseStatusException notFound() {
    return new ResponseStatusException(HttpStatus.NOT_FOUND, "Criança não encontrada.");
  }
}
