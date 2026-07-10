package br.com.crescer.backend.auth.password;

import br.com.crescer.backend.auth.LoginRateLimiter;
import br.com.crescer.backend.auth.password.dto.ForgotPasswordRequest;
import br.com.crescer.backend.auth.password.dto.ResetPasswordRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Redefinição de senha por e-mail (público). Ambas as rotas são limitadas por origem, reusando o
 * mesmo controle de força bruta do login. O "esqueci a senha" responde sempre igual, exista ou não
 * a conta (sem enumeração de usuários — A07).
 */
@RestController
@RequestMapping("/api/v1/auth/password")
public class PasswordResetController {

  private final PasswordService passwordService;
  private final LoginRateLimiter rateLimiter;

  public PasswordResetController(PasswordService passwordService, LoginRateLimiter rateLimiter) {
    this.passwordService = passwordService;
    this.rateLimiter = rateLimiter;
  }

  @PostMapping("/forgot")
  @ResponseStatus(HttpStatus.ACCEPTED)
  public void forgot(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {
    rateLimiter.check(http.getRemoteAddr());
    passwordService.requestReset(request.email());
  }

  @PostMapping("/reset")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void reset(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {
    rateLimiter.check(http.getRemoteAddr());
    passwordService.reset(request.token(), request.newPassword());
  }
}
