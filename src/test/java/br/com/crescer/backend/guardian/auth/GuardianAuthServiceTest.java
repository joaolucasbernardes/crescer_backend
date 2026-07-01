package br.com.crescer.backend.guardian.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.guardian.Guardian;
import br.com.crescer.backend.security.jwt.TokenPair;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

/**
 * Decisão de login do responsável: só emite tokens com credencial válida e conta habilitada. Toda
 * recusa devolve o mesmo 401 genérico (sem enumeração de usuários). Camada de serviço, sem banco.
 */
@ExtendWith(MockitoExtension.class)
class GuardianAuthServiceTest {

  @Mock private GuardianAccountRepository accounts;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private GuardianTokenService tokenService;
  @InjectMocks private GuardianAuthService service;

  private static GuardianAccount account(boolean enabled) {
    Guardian guardian =
        new Guardian(new Clinic("Clínica"), "Maria", "12345678901", "maria@lar.com", "11999999999");
    GuardianAccount account = new GuardianAccount(guardian, "maria@lar.com", "stored-hash");
    account.setEnabled(enabled);
    return account;
  }

  @Test
  void issuesTokensForValidCredentials() {
    when(accounts.findByEmail("maria@lar.com")).thenReturn(Optional.of(account(true)));
    when(passwordEncoder.matches("s3nha", "stored-hash")).thenReturn(true);
    when(tokenService.issue(any())).thenReturn(new TokenPair("access", "refresh", 900L));

    var response = service.login("Maria@Lar.com ", "s3nha");

    assertThat(response.accessToken()).isEqualTo("access");
    assertThat(response.refreshToken()).isEqualTo("refresh");
    assertThat(response.tokenType()).isEqualTo("Bearer");
  }

  @Test
  void rejectsUnknownEmailWithoutRevealingIt() {
    when(accounts.findByEmail("ghost@lar.com")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.login("ghost@lar.com", "s3nha"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    verify(tokenService, never()).issue(any());
  }

  @Test
  void rejectsWrongPassword() {
    when(accounts.findByEmail("maria@lar.com")).thenReturn(Optional.of(account(true)));
    when(passwordEncoder.matches("errada", "stored-hash")).thenReturn(false);

    assertThatThrownBy(() -> service.login("maria@lar.com", "errada"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    verify(tokenService, never()).issue(any());
  }

  @Test
  void rejectsDisabledAccount() {
    when(accounts.findByEmail("maria@lar.com")).thenReturn(Optional.of(account(false)));

    assertThatThrownBy(() -> service.login("maria@lar.com", "s3nha"))
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);

    verify(tokenService, never()).issue(any());
  }
}
