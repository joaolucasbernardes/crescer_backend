package br.com.crescer.backend.auth;

import br.com.crescer.backend.auth.dto.LoginRequest;
import br.com.crescer.backend.auth.dto.LoginResponse;
import br.com.crescer.backend.auth.dto.RefreshRequest;
import br.com.crescer.backend.auth.dto.TokenResponse;
import br.com.crescer.backend.security.SecurityUser;
import br.com.crescer.backend.security.jwt.TokenService;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Autenticação: login (senha), rotação de refresh token e logout. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private static final String LOGIN_METRIC = "crescer.auth.login";

  private final AuthenticationManager authenticationManager;
  private final TokenService tokenService;
  private final LoginRateLimiter rateLimiter;
  private final AuthService authService;
  private final MeterRegistry metrics;

  public AuthController(
      AuthenticationManager authenticationManager,
      TokenService tokenService,
      LoginRateLimiter rateLimiter,
      AuthService authService,
      MeterRegistry metrics) {
    this.authenticationManager = authenticationManager;
    this.tokenService = tokenService;
    this.rateLimiter = rateLimiter;
    this.authService = authService;
    this.metrics = metrics;
  }

  @PostMapping("/login")
  public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
    // O 429 do limite fica fora da contagem — não é uma falha de credencial.
    rateLimiter.check(http.getRemoteAddr());
    try {
      Authentication authentication =
          authenticationManager.authenticate(
              new UsernamePasswordAuthenticationToken(request.email(), request.password()));
      SecurityUser principal = (SecurityUser) authentication.getPrincipal();
      LoginResponse response = authService.login(principal.getDomainUser().getId(), request.code());
      count(outcome(response));
      return response;
    } catch (AuthenticationException | ResponseStatusException e) {
      // Senha errada ou código MFA inválido: sinal de segurança para alertar sobre força bruta.
      count("failure");
      throw e;
    }
  }

  private void count(String outcome) {
    metrics.counter(LOGIN_METRIC, "outcome", outcome).increment();
  }

  private static String outcome(LoginResponse response) {
    return switch (response.status()) {
      case "AUTHENTICATED" -> "success";
      case "MFA_REQUIRED" -> "mfa_challenge";
      case "MFA_SETUP_REQUIRED" -> "mfa_setup";
      default -> "other";
    };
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
