package br.com.crescer.backend.doctor;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.doctor.dto.DoctorResponse;
import br.com.crescer.backend.doctor.dto.PatientDoctorResponse;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Vincula médicos a pacientes (M2M). Um paciente só é atendido/agendado por quem está vinculado, e
 * mantém sempre ao menos um médico (invariante garantida aqui, no domínio). O acesso ao paciente
 * respeita o papel do ator ({@link PatientAccessService}): admin/secretária gerenciam qualquer
 * paciente da clínica; um MEDICO só os que já são dele. Isolado por clínica (P-06).
 */
@Service
public class PatientDoctorService {

  // Todo paciente mantém ao menos este número de médicos responsáveis (não pode ficar órfão).
  private static final long MINIMUM_DOCTORS = 1;

  private final PatientDoctorLinkRepository links;
  private final PatientAccessService patientAccess;
  private final ClinicRepository clinics;
  private final UserRepository users;

  public PatientDoctorService(
      PatientDoctorLinkRepository links,
      PatientAccessService patientAccess,
      ClinicRepository clinics,
      UserRepository users) {
    this.links = links;
    this.patientAccess = patientAccess;
    this.clinics = clinics;
    this.users = users;
  }

  /** Médicos ativos da clínica, para os seletores da equipe. */
  @Transactional(readOnly = true)
  public List<DoctorResponse> listDoctors() {
    return users.findAllByClinic(currentClinicId()).stream()
        .filter(User::isActive)
        .filter(u -> u.getRoles().contains(Role.MEDICO))
        .map(DoctorMapper::toDoctor)
        .toList();
  }

  @Transactional(readOnly = true)
  public List<PatientDoctorResponse> listByPatient(UUID patientId) {
    patientAccess.requireAccessible(patientId); // 404 se o ator não pode ver este paciente
    return links.findByPatient(patientId).stream().map(DoctorMapper::toLink).toList();
  }

  @Transactional
  public PatientDoctorResponse link(UUID patientId, UUID doctorId) {
    Patient patient = patientAccess.requireAccessible(patientId);
    UUID clinicId = currentClinicId();
    User doctor = resolveDoctor(doctorId, clinicId);

    if (links.existsByPatientIdAndDoctorId(patientId, doctorId)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Médico já vinculado a este paciente.");
    }

    Clinic clinic = clinics.getReferenceById(clinicId);
    PatientDoctorLink link =
        new PatientDoctorLink(
            clinic, patient, doctor, Instant.now(), CurrentActor.id().orElse(null));
    return DoctorMapper.toLink(links.save(link));
  }

  @Transactional
  public void unlink(UUID patientId, UUID doctorId) {
    patientAccess.requireAccessible(patientId);
    PatientDoctorLink link =
        links
            .findScoped(patientId, doctorId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vínculo não encontrado."));
    // Invariante ≥1 médico: um paciente sem médico sumiria de todas as telas (P-06). Correção =
    // vincular outro médico antes de remover este.
    if (links.countByPatientId(patientId) <= MINIMUM_DOCTORS) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "O paciente precisa de ao menos um médico responsável.");
    }
    links.delete(link);
  }

  /**
   * Vincula os médicos escolhidos no cadastro do paciente, na mesma transação da criação. Recebe a
   * entidade já criada (o vínculo ainda não existe, então não dá para resolver por acesso). Garante
   * a invariante "todo paciente tem ≥1 médico" (RN análoga ao responsável), validada no domínio.
   */
  @Transactional
  public void linkAll(Patient patient, List<UUID> doctorIds, UUID actorId) {
    if (doctorIds == null || doctorIds.isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Informe ao menos um médico responsável.");
    }
    UUID clinicId = currentClinicId();
    Clinic clinic = clinics.getReferenceById(clinicId);
    for (UUID doctorId : doctorIds.stream().distinct().toList()) {
      User doctor = resolveDoctor(doctorId, clinicId);
      links.save(new PatientDoctorLink(clinic, patient, doctor, Instant.now(), actorId));
    }
  }

  private User resolveDoctor(UUID doctorId, UUID clinicId) {
    User doctor =
        users
            .findScopedById(doctorId, clinicId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Médico inválido."));
    if (!doctor.isActive() || !doctor.getRoles().contains(Role.MEDICO)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "O usuário selecionado não é um médico ativo.");
    }
    return doctor;
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
