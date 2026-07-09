package br.com.crescer.backend.doctor;

import br.com.crescer.backend.doctor.dto.DoctorResponse;
import br.com.crescer.backend.doctor.dto.PatientDoctorResponse;
import br.com.crescer.backend.user.User;

/** Converte usuários/vínculos nas respostas de médico. Estático; nunca expõe a entidade crua. */
public final class DoctorMapper {

  private DoctorMapper() {}

  public static DoctorResponse toDoctor(User doctor) {
    return new DoctorResponse(doctor.getId(), doctor.getName());
  }

  public static PatientDoctorResponse toLink(PatientDoctorLink link) {
    User doctor = link.getDoctor();
    return new PatientDoctorResponse(doctor.getId(), doctor.getName(), link.getAssignedAt());
  }
}
