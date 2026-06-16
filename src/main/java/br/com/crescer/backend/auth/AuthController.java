package br.com.crescer.backend.auth;

import br.com.crescer.backend.auth.dto.LoginRequest;
import br.com.crescer.backend.auth.dto.LoginResponse;
import br.com.crescer.backend.auth.dto.RefreshRequest;
import br.com.crescer.backend.auth.dto.TokenResponse;
import br.com.crescer.backend.security.SecurityUser;
import br.com.crescer.backend.security.jwt.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Autenticação: login (senha), rotação de refresh token e logout. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final TokenService tokenService;
  private final LoginRateLimiter rateLimiter;
  private final AuthService authService;

  public AuthController(
      AuthenticationManager authenticationManager,
      TokenService tokenService,
      LoginRateLimiter rateLimiter,
      AuthService authService) {
    this.authenticationManager = authenticationManager;
    this.tokenService = tokenService;
    this.rateLimiter = rateLimiter;
    this.authService = authService;
  }

  @PostMapping("/login")
  public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
    rateLimiter.check(http.getRemoteAddr());
    Authentication authentication =
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.email(), request.password()));
    SecurityUser principal = (SecurityUser) authentication.getPrincipal();
    return authService.login(principal.getDomainUser().getId(), request.code());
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
