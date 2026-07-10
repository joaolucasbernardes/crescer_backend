package br.com.crescer.backend.admin;

import br.com.crescer.backend.admin.dto.AdminUserResponse;
import br.com.crescer.backend.admin.dto.CreateUserRequest;
import br.com.crescer.backend.auth.password.PasswordService;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.security.CurrentActor;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gestão de usuários pela administração da clínica. Tudo é escopado pela clínica do tenant (P-06):
 * um admin nunca enxerga nem altera usuário de outra clínica. Há salvaguardas para não deixar a
 * clínica sem administrador e para o admin não desativar a si mesmo.
 */
@Service
public class AdminUserService {

  private final UserRepository users;
  private final ClinicRepository clinics;
  private final PasswordEncoder passwordEncoder;
  private final AdminUserMapper mapper;
  private final PasswordService passwordService;

  public AdminUserService(
      UserRepository users,
      ClinicRepository clinics,
      PasswordEncoder passwordEncoder,
      AdminUserMapper mapper,
      PasswordService passwordService) {
    this.users = users;
    this.clinics = clinics;
    this.passwordEncoder = passwordEncoder;
    this.mapper = mapper;
    this.passwordService = passwordService;
  }

  @Transactional(readOnly = true)
  public List<AdminUserResponse> list() {
    return users.findAllByClinic(currentClinicId()).stream().map(mapper::toResponse).toList();
  }

  @Transactional
  public AdminUserResponse create(CreateUserRequest request) {
    if (users.existsByEmail(request.email())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado.");
    }
    Clinic clinic = clinics.getReferenceById(currentClinicId());
    User user =
        new User(
            clinic,
            request.name(),
            request.email(),
            passwordEncoder.encode(request.password()),
            request.roles());
    return mapper.toResponse(users.save(user));
  }

  @Transactional
  public AdminUserResponse setActive(UUID id, boolean active) {
    User user = findScoped(id);
    if (!active) {
      if (id.equals(CurrentActor.id().orElse(null))) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Você não pode desativar o próprio usuário.");
      }
      ensureNotLastAdmin(user, "Não é possível desativar o último administrador ativo.");
    }
    user.setActive(active);
    return mapper.toResponse(user);
  }

  @Transactional
  public AdminUserResponse setRoles(UUID id, Set<Role> roles) {
    User user = findScoped(id);
    if (!roles.contains(Role.ADMIN)) {
      ensureNotLastAdmin(user, "Não é possível remover o último administrador ativo.");
    }
    user.setRoles(roles);
    return mapper.toResponse(user);
  }

  /**
   * Reinicia o segundo fator: limpa o segredo e desabilita o MFA, de modo que no próximo login o
   * usuário configure um novo autenticador. Útil quando ele perde o aparelho.
   */
  @Transactional
  public AdminUserResponse resetMfa(UUID id) {
    User user = findScoped(id);
    user.setMfaSecret(null);
    user.setMfaEnabled(false);
    return mapper.toResponse(user);
  }

  /**
   * Aciona a redefinição de senha de um usuário da clínica: envia a ele o link por e-mail (o admin
   * nunca escolhe nem vê a senha). Escopado pela clínica, como as demais ações administrativas.
   */
  @Transactional(readOnly = true)
  public void requestPasswordReset(UUID id) {
    passwordService.sendResetLink(findScoped(id));
  }

  /** Falha se o usuário é o último admin ativo da clínica (impede a clínica ficar sem gestão). */
  private void ensureNotLastAdmin(User user, String message) {
    boolean isActiveAdmin = user.isActive() && user.getRoles().contains(Role.ADMIN);
    if (isActiveAdmin && users.countOtherActiveAdmins(currentClinicId(), user.getId()) == 0) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
  }

  private User findScoped(UUID id) {
    return users
        .findScopedById(id, currentClinicId())
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado."));
  }

  private static UUID currentClinicId() {
    UUID clinicId = TenantContext.getClinicId();
    if (clinicId == null) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Clínica não identificada.");
    }
    return clinicId;
  }
}
