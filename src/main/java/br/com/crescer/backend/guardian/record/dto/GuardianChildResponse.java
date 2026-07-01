package br.com.crescer.backend.guardian.record.dto;

import br.com.crescer.backend.guardian.GuardianPatientLink;
import br.com.crescer.backend.guardian.Relationship;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import java.time.LocalDate;
import java.util.UUID;

/** Resumo de uma criança para a lista de filhos no app da família, com o grau de parentesco. */
public record GuardianChildResponse(
    UUID id, String fullName, LocalDate birthDate, BiologicalSex sex, Relationship relationship) {

  public static GuardianChildResponse of(GuardianPatientLink link) {
    Patient patient = link.getPatient();
    return new GuardianChildResponse(
        patient.getId(),
        patient.getFullName(),
        patient.getBirthDate(),
        patient.getSex(),
        link.getRelationship());
  }
}
