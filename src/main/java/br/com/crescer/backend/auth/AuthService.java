package br.com.crescer.backend.auth;

import br.com.crescer.backend.auth.dto.LoginResponse;
import br.com.crescer.backend.auth.dto.TokenResponse;
import br.com.crescer.backend.security.jwt.TokenService;
import br.com.crescer.backend.security.mfa.TotpService;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Conclui o login após a senha já ter sido validada. Perfis clínicos precisam de MFA (RN-19): no
 * primeiro acesso o segredo é gerado e devolvido para configuração; nos seguintes, exige-se o
 * código TOTP antes de emitir tokens. Sem código válido, nenhum token é emitido (falha fechada).
 */
@Service
public class AuthService {

  private final TotpService totp;
  private final TokenService tokenService;
  private final UserRepository users;
  private final String mfaIssuer;

  public AuthService(
      TotpService totp,
      TokenService tokenService,
      UserRepository users,
      @Value("${crescer.mfa.issuer:Crescer}") String mfaIssuer) {
    this.totp = totp;
    this.tokenService = tokenService;
    this.users = users;
    this.mfaIssuer = mfaIssuer;
  }

  @Transactional
  public LoginResponse login(UUID userId, String code) {
    User user =
        users
            .findById(userId)
            .filter(User::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

    if (!user.hasClinicalRole()) {
      return authenticated(user);
    }
    if (!user.isMfaEnabled()) {
      return enroll(user, code);
    }
    if (code == null) {
      return LoginResponse.mfaRequired();
    }
    if (!totp.verify(user.getMfaSecret(), code)) {
      throw invalidCode();
    }
    return authenticated(user);
  }

  /**
   * Primeira configuração: gera o segredo, e só habilita o MFA quando um código válido confirma.
   */
  private LoginResponse enroll(User user, String code) {
    String secret = user.getMfaSecret();
    if (secret == null) {
      secret = totp.generateSecret();
      user.setMfaSecret(secret);
    }
    if (code == null) {
      return LoginResponse.mfaSetupRequired(
          secret, totp.otpauthUri(user.getEmail(), mfaIssuer, secret));
    }
    if (!totp.verify(secret, code)) {
      throw invalidCode();
    }
    user.setMfaEnabled(true);
    return authenticated(user);
  }

  private LoginResponse authenticated(User user) {
    return LoginResponse.authenticated(TokenResponse.of(tokenService.issue(user)));
  }

  private static ResponseStatusException invalidCode() {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Código de verificação inválido");
  }
}
