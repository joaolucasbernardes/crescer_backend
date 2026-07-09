package br.com.crescer.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.auth.dto.LoginResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.security.jwt.TokenService;
import br.com.crescer.backend.security.mfa.TotpService;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gate de MFA no login. A secretária acessa dado sensível de criança, então também passa pelo
 * segundo fator (RN-19): nunca recebe tokens só com a senha. Camada de serviço, sem banco
 * (Mockito).
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

  @Mock private TotpService totp;
  @Mock private TokenService tokenService;
  @Mock private UserRepository users;

  private AuthService service;

  private static final UUID USER = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new AuthService(totp, tokenService, users, "Crescer");
  }

  private User secretary() {
    return new User(
        new Clinic("Clínica"),
        "Recepção",
        "recepcao@clinica.com",
        "hash",
        EnumSet.of(Role.SECRETARIA));
  }

  @Test
  void secretaryFirstLoginRequiresMfaEnrollmentInsteadOfTokens() {
    when(users.findById(USER)).thenReturn(Optional.of(secretary()));
    when(totp.generateSecret()).thenReturn("NEWSECRET");
    when(totp.otpauthUri(eq("recepcao@clinica.com"), eq("Crescer"), eq("NEWSECRET")))
        .thenReturn("otpauth://totp/Crescer:recepcao@clinica.com?secret=NEWSECRET");

    LoginResponse response = service.login(USER, null);

    assertThat(response.status()).isEqualTo("MFA_SETUP_REQUIRED");
    assertThat(response.tokens()).isNull();
    verify(tokenService, never()).issue(any());
  }

  @Test
  void secretaryWithMfaEnabledIsChallengedWhenCodeMissing() {
    User user = secretary();
    user.setMfaSecret("SECRET");
    user.setMfaEnabled(true);
    when(users.findById(USER)).thenReturn(Optional.of(user));

    LoginResponse response = service.login(USER, null);

    assertThat(response.status()).isEqualTo("MFA_REQUIRED");
    verify(tokenService, never()).issue(any());
  }

  @Test
  void secretaryWithWrongCodeIsRejected() {
    User user = secretary();
    user.setMfaSecret("SECRET");
    user.setMfaEnabled(true);
    when(users.findById(USER)).thenReturn(Optional.of(user));
    when(totp.verify("SECRET", "000000")).thenReturn(false);

    assertThatThrownBy(() -> service.login(USER, "000000"))
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    verify(tokenService, never()).issue(any());
  }
}
