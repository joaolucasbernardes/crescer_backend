package br.com.crescer.backend.guardian.auth;

import br.com.crescer.backend.auth.LoginRateLimiter;
import br.com.crescer.backend.auth.dto.RefreshRequest;
import br.com.crescer.backend.auth.dto.TokenResponse;
import br.com.crescer.backend.guardian.auth.dto.GuardianLoginRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Autenticação do app da família (responsável): login por senha, rotação de refresh token e logout.
 * Separado do fluxo clínico ({@code /api/v1/auth}) — sem MFA, com o mesmo rate limiting por origem.
 */
@RestController
@RequestMapping("/api/v1/guardian/auth")
public class GuardianAuthController {

  private final GuardianAuthService authService;
  private final GuardianTokenService tokenService;
  private final LoginRateLimiter rateLimiter;

  public GuardianAuthController(
      GuardianAuthService authService,
      GuardianTokenService tokenService,
      LoginRateLimiter rateLimiter) {
    this.authService = authService;
    this.tokenService = tokenService;
    this.rateLimiter = rateLimiter;
  }

  @PostMapping("/login")
  public TokenResponse login(
      @Valid @RequestBody GuardianLoginRequest request, HttpServletRequest http) {
    rateLimiter.check(http.getRemoteAddr());
    return authService.login(request.email(), request.password());
  }

  @PostMapping("/refresh")
  public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
    return TokenResponse.of(tokenService.refresh(request.refreshToken()));
  }

  @PostMapping("/logout")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void logout(@Valid @RequestBody RefreshRequest request) {
    tokenService.revoke(request.refreshToken());
  }
}
