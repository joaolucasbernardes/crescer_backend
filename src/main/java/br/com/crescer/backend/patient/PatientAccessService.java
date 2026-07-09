package br.com.crescer.backend.patient;

import br.com.crescer.backend.security.CurrentActor;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Resolve o acesso a um paciente conforme o papel do ator (P-06): ADMIN/SECRETARIA administram a
 * clínica inteira e enxergam todos; um MEDICO só enxerga os pacientes vinculados a ele. Buscar um
 * paciente fora do escopo retorna 404 (nunca vaza a existência do registro). Reutilizado pelo
 * agendamento e pela gestão de vínculos, para a regra viver num lugar só.
 */
@Service
public class PatientAccessService {

  private final PatientRepository patients;

  public PatientAccessService(PatientRepository patients) {
    this.patients = patients;
  }

  /** Paciente acessível ao ator atual, ou 404. Roda na transação de quem chama. */
  public Patient requireAccessible(UUID patientId) {
    Optional<Patient> found;
    if (CurrentActor.managesWholeClinic()) {
      found = patients.findScopedById(patientId);
    } else {
      UUID doctorId = CurrentActor.id().orElse(null);
      found =
          doctorId == null
              ? Optional.empty()
              : patients.findScopedByIdForDoctor(patientId, doctorId);
    }
    return found.orElseThrow(
        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
  }
}
