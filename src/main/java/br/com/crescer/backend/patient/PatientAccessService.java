package br.com.crescer.backend.patient;

import br.com.crescer.backend.security.CurrentActor;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Resolve o acesso a um paciente conforme o papel do ator (P-06): ADMIN/SECRETARIA administram a
 * clínica inteira e enxergam todos; um MEDICO só enxerga os pacientes vinculados a ele; o
 * responsável (app da família) só as crianças vinculadas à sua conta. Qualquer outro ator é negado.
 * Buscar um paciente fora do escopo retorna 404 (nunca vaza a existência do registro). Todo serviço
 * que recebe o id de um paciente passa por aqui, para a regra viver num lugar só.
 */
@Service
public class PatientAccessService {

  private static final String DOCTOR_ROLE = "MEDICO";
  private static final String GUARDIAN_ROLE = "RESPONSAVEL";

  private final PatientRepository patients;

  public PatientAccessService(PatientRepository patients) {
    this.patients = patients;
  }

  /** Paciente acessível ao ator atual, ou 404. Roda na transação de quem chama. */
  public Patient requireAccessible(UUID patientId) {
    return find(patientId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }

  /**
   * Se o ator atual alcança o paciente. Para quem busca um recurso pelo id dele (cobrança, recibo):
   * a resposta fora do escopo é o 404 do próprio recurso, sem revelar de qual paciente ele é.
   */
  public boolean canAccess(UUID patientId) {
    return find(patientId).isPresent();
  }

  /**
   * Médico que restringe as listagens que cruzam pacientes (cobranças, notificações): vazio para
   * quem administra a clínica inteira; o próprio usuário para os demais.
   */
  public Optional<UUID> doctorScope() {
    if (CurrentActor.managesWholeClinic()) {
      return Optional.empty();
    }
    return Optional.of(
        CurrentActor.id()
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Usuário não identificado.")));
  }

  private Optional<Patient> find(UUID patientId) {
    if (CurrentActor.managesWholeClinic()) {
      return patients.findScopedById(patientId);
    }
    Optional<UUID> actorId = CurrentActor.id();
    if (actorId.isEmpty()) {
      return Optional.empty();
    }
    if (CurrentActor.hasAnyRole(DOCTOR_ROLE)) {
      return patients.findScopedByIdForDoctor(patientId, actorId.get());
    }
    if (CurrentActor.hasAnyRole(GUARDIAN_ROLE)) {
      return patients.findByIdForGuardianAccount(patientId, actorId.get());
    }
    return Optional.empty(); // papel sem regra de acesso a paciente: nega (P-01)
  }
}
