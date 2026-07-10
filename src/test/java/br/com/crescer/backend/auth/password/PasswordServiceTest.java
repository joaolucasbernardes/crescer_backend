package br.com.crescer.backend.auth.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.security.jwt.TokenService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

/**
 * Troca e redefinição de senha: confere invariantes de segurança (senha atual exigida, sessões
 * revogadas ao trocar, sem enumeração de e-mail, token de uso único). Camada de serviço (Mockito).
 */
@ExtendWith(MockitoExtension.class)
class PasswordServiceTest {

  @Mock private UserRepository users;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private PasswordResetTokenStore resetTokens;
  @Mock private PasswordResetMailer mailer;
  @Mock private TokenService tokenService;

  private final PasswordResetProperties props = new PasswordResetProperties();
  private PasswordService service;

  private static final UUID USER = UUID.randomUUID();

  @BeforeEach
  void setUp() {
    service = new PasswordService(users, passwordEncoder, resetTokens, mailer, props, tokenService);
  }

  private User user() {
    return new User(
        new Clinic("Clínica"), "Dra. Ana", "ana@clinica.com", "OLD_HASH", EnumSet.of(Role.MEDICO));
  }

  @Test
  void changeRejectsWrongCurrentPassword() {
    when(users.findById(USER)).thenReturn(Optional.of(user()));
    when(passwordEncoder.matches("errada", "OLD_HASH")).thenReturn(false);

    assertBadRequest(() -> service.change(USER, "errada", "NovaSenha1"));
    verify(tokenService, never()).revokeAllSessions(any());
    verify(passwordEncoder, never()).encode(anyString());
  }

  @Test
  void changeAppliesNewHashAndRevokesEverySession() {
    User user = user();
    when(users.findById(USER)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("SenhaAtual1", "OLD_HASH")).thenReturn(true);
    when(passwordEncoder.matches("NovaSenha1", "OLD_HASH")).thenReturn(false);
    when(passwordEncoder.encode("NovaSenha1")).thenReturn("NEW_HASH");

    service.change(USER, "SenhaAtual1", "NovaSenha1");

    assertThat(user.getPasswordHash()).isEqualTo("NEW_HASH");
    verify(tokenService).revokeAllSessions(any());
  }

  @Test
  void resetRejectsInvalidToken() {
    when(resetTokens.consume("tok")).thenReturn(Optional.empty());

    assertBadRequest(() -> service.reset("tok", "NovaSenha1"));
    verify(tokenService, never()).revokeAllSessions(any());
  }

  @Test
  void resetConsumesTokenAppliesHashAndRevokesSessions() {
    User user = user();
    when(resetTokens.consume("tok")).thenReturn(Optional.of(USER));
    when(users.findById(USER)).thenReturn(Optional.of(user));
    when(passwordEncoder.encode("NovaSenha1")).thenReturn("NEW_HASH");

    service.reset("tok", "NovaSenha1");

    assertThat(user.getPasswordHash()).isEqualTo("NEW_HASH");
    verify(tokenService).revokeAllSessions(any());
  }

  @Test
  void requestResetIsSilentWhenEmailIsUnknown() {
    when(users.findByEmail("ninguem@clinica.com")).thenReturn(Optional.empty());

    service.requestReset("ninguem@clinica.com");

    verifyNoInteractions(resetTokens, mailer);
  }

  @Test
  void requestResetStoresTokenAndSendsLinkWhenUserExists() {
    when(users.findByEmail("ana@clinica.com")).thenReturn(Optional.of(user()));

    service.requestReset("ana@clinica.com");

    verify(resetTokens).store(anyString(), any(), eq(props.getTokenTtl()));
    verify(mailer).sendResetLink(eq("ana@clinica.com"), anyString());
  }

  private static void assertBadRequest(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
