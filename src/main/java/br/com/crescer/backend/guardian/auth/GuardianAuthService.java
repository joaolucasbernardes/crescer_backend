package br.com.crescer.backend.guardian.auth;

import br.com.crescer.backend.auth.dto.TokenResponse;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Login do responsável: valida a senha e emite tokens. Falha fechada (P-07) e com mensagem genérica
 * — o mesmo 401 para e-mail inexistente, senha errada ou conta desabilitada, para não revelar quais
 * e-mails têm conta (enumeração de usuários). A contenção de força bruta fica no rate limiter
 * (A07).
 */
@Service
public class GuardianAuthService {

  private final GuardianAccountRepository accounts;
  private final PasswordEncoder passwordEncoder;
  private final GuardianTokenService tokenService;

  public GuardianAuthService(
      GuardianAccountRepository accounts,
      PasswordEncoder passwordEncoder,
      GuardianTokenService tokenService) {
    this.accounts = accounts;
    this.passwordEncoder = passwordEncoder;
    this.tokenService = tokenService;
  }

  @Transactional(readOnly = true)
  public TokenResponse login(String email, String rawPassword) {
    GuardianAccount account =
        accounts
            .findByEmail(normalize(email))
            .filter(GuardianAccount::isEnabled)
            .orElseThrow(GuardianAuthService::invalidCredentials);

    if (!passwordEncoder.matches(rawPassword, account.getPasswordHash())) {
      throw invalidCredentials();
    }
    return TokenResponse.of(tokenService.issue(account));
  }

  private static String normalize(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }

  private static ResponseStatusException invalidCredentials() {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos");
  }
}
