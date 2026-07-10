package br.com.crescer.backend.auth.password;

import br.com.crescer.backend.security.jwt.TokenService;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Troca e redefinição de senha. Uma troca bem-sucedida invalida todas as outras sessões (revoga os
 * refresh tokens — A07). A redefinição por e-mail nunca revela se o e-mail existe (evita enumeração
 * de usuários): o endpoint responde igual com ou sem conta, e só há efeito quando a conta existe.
 */
@Service
public class PasswordService {

  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final PasswordResetTokenStore resetTokens;
  private final PasswordResetMailer mailer;
  private final PasswordResetProperties props;
  private final TokenService tokenService;
  private final SecureRandom random = new SecureRandom();

  public PasswordService(
      UserRepository users,
      PasswordEncoder passwordEncoder,
      PasswordResetTokenStore resetTokens,
      PasswordResetMailer mailer,
      PasswordResetProperties props,
      TokenService tokenService) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.resetTokens = resetTokens;
    this.mailer = mailer;
    this.props = props;
    this.tokenService = tokenService;
  }

  /** Troca a própria senha: confere a atual, aplica a nova e desconecta as demais sessões. */
  @Transactional
  public void change(UUID userId, String currentPassword, String newPassword) {
    User user =
        users
            .findById(userId)
            .filter(User::isActive)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha atual incorreta.");
    }
    if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A nova senha deve ser diferente da atual.");
    }
    applyNewPassword(user, newPassword);
  }

  /**
   * Pedido público de redefinição ("esqueci a senha"). Silencioso quanto à existência do e-mail: só
   * gera e envia o link se houver uma conta ativa; do contrário não faz nada (sem enumeração).
   */
  @Transactional(readOnly = true)
  public void requestReset(String email) {
    users.findByEmail(email).filter(User::isActive).ifPresent(this::sendResetLink);
  }

  /** Dispara o link para um usuário já resolvido (ex.: redefinição acionada pelo admin). */
  public void sendResetLink(User user) {
    String token = newToken();
    resetTokens.store(token, user.getId(), props.getTokenTtl());
    mailer.sendResetLink(user.getEmail(), token);
  }

  /**
   * Conclui a redefinição pelo token do e-mail: uso único, aplica a nova senha e desconecta tudo.
   */
  @Transactional
  public void reset(String token, String newPassword) {
    UUID userId =
        resetTokens
            .consume(token)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Link inválido ou expirado."));
    User user =
        users
            .findById(userId)
            .filter(User::isActive)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Usuário indisponível."));
    applyNewPassword(user, newPassword);
  }

  private void applyNewPassword(User user, String newPassword) {
    user.setPasswordHash(passwordEncoder.encode(newPassword));
    // Toda sessão aberta cai: quem sabia a senha antiga perde o acesso imediatamente (A07).
    tokenService.revokeAllSessions(user.getId());
  }

  private String newToken() {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }
}
