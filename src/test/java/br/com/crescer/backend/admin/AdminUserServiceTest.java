package br.com.crescer.backend.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.admin.dto.CreateUserRequest;
import br.com.crescer.backend.auth.password.PasswordService;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gestão de usuários pelo admin: salvaguardas que impedem deixar a clínica sem administrador e
 * garantem unicidade de e-mail. Camada de serviço, sem banco (Mockito).
 */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

  @Mock private UserRepository users;
  @Mock private ClinicRepository clinics;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private AdminUserMapper mapper;
  @Mock private PasswordService passwordService;
  @InjectMocks private AdminUserService service;

  private static final UUID CLINIC = UUID.randomUUID();
  private static final UUID USER = UUID.randomUUID();

  @BeforeEach
  void setTenant() {
    TenantContext.setClinicId(CLINIC);
  }

  @AfterEach
  void clearTenant() {
    TenantContext.clear();
  }

  private User admin() {
    return new User(
        new Clinic("Clínica"), "Dra. Ana", "ana@clinica.com", "hash", roles(Role.ADMIN));
  }

  private static Set<Role> roles(Role... values) {
    return EnumSet.copyOf(Set.of(values));
  }

  @Test
  void rejectsDeactivatingLastActiveAdmin() {
    when(users.findScopedById(eq(USER), any())).thenReturn(Optional.of(admin()));
    when(users.countOtherActiveAdmins(any(), any())).thenReturn(0L);

    assertConflict(() -> service.setActive(USER, false));
  }

  @Test
  void allowsDeactivatingAdminWhenAnotherRemains() {
    User admin = admin();
    when(users.findScopedById(eq(USER), any())).thenReturn(Optional.of(admin));
    when(users.countOtherActiveAdmins(any(), any())).thenReturn(1L);

    service.setActive(USER, false);

    assertThat(admin.isActive()).isFalse();
  }

  @Test
  void rejectsRemovingAdminRoleFromLastAdmin() {
    when(users.findScopedById(eq(USER), any())).thenReturn(Optional.of(admin()));
    when(users.countOtherActiveAdmins(any(), any())).thenReturn(0L);

    assertConflict(() -> service.setRoles(USER, roles(Role.MEDICO)));
  }

  @Test
  void rejectsDuplicateEmailOnCreate() {
    when(users.existsByEmail("ana@clinica.com")).thenReturn(true);

    assertConflict(
        () ->
            service.create(
                new CreateUserRequest(
                    "Ana", "ana@clinica.com", "senhaSegura1", roles(Role.SECRETARIA))));
  }

  @Test
  void resetMfaClearsSecretSoNextLoginReenrolls() {
    User user = admin();
    user.setMfaSecret("OLDSECRET");
    user.setMfaEnabled(true);
    when(users.findScopedById(eq(USER), any())).thenReturn(Optional.of(user));

    service.resetMfa(USER);

    assertThat(user.getMfaSecret()).isNull();
    assertThat(user.isMfaEnabled()).isFalse();
  }

  private static void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
  }
}
