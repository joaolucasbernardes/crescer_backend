package br.com.crescer.backend.security.jwt;

import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Emite access tokens (JWT RS256) e gerencia refresh tokens com rotação no Redis. */
@Service
public class TokenService {

  private final JwtEncoder encoder;
  private final JwtProperties props;
  private final RefreshTokenStore refreshStore;
  private final UserRepository users;
  private final SecureRandom random = new SecureRandom();

  public TokenService(
      JwtEncoder encoder,
      JwtProperties props,
      RefreshTokenStore refreshStore,
      UserRepository users) {
    this.encoder = encoder;
    this.props = props;
    this.refreshStore = refreshStore;
    this.users = users;
  }

  /** Emite um novo par de tokens para o usuário. */
  public TokenPair issue(User user) {
    Instant now = Instant.now();
    List<String> roles = user.getRoles().stream().map(Role::name).toList();

    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(props.getIssuer())
            .issuedAt(now)
            .expiresAt(now.plus(props.getAccessTtl()))
            .subject(user.getId().toString())
            .claim("email", user.getEmail())
            .claim("clinic_id", user.getClinic().getId().toString())
            .claim("roles", roles)
            .build();

    String accessToken =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(() -> "RS256").build(), claims))
            .getTokenValue();

    String refreshToken = newRefreshToken();
    refreshStore.store(refreshToken, user.getId(), props.getRefreshTtl());

    return new TokenPair(accessToken, refreshToken, props.getAccessTtl().toSeconds());
  }

  /** Valida e rotaciona o refresh token, emitindo um novo par. */
  public TokenPair refresh(String refreshToken) {
    UUID userId = refreshStore.findUser(refreshToken).orElseThrow(TokenService::invalidRefresh);
    // Rotação: o refresh usado é invalidado imediatamente.
    refreshStore.revoke(refreshToken);
    User user =
        users.findById(userId).filter(User::isActive).orElseThrow(TokenService::invalidRefresh);
    return issue(user);
  }

  /** Revoga um refresh token (logout). */
  public void revoke(String refreshToken) {
    refreshStore.revoke(refreshToken);
  }

  /** Revoga todas as sessões do usuário — usado ao trocar/redefinir a senha (A07). */
  public void revokeAllSessions(UUID userId) {
    refreshStore.revokeAllForUser(userId);
  }

  private String newRefreshToken() {
    byte[] bytes = new byte[32];
    random.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private static ResponseStatusException invalidRefresh() {
    return new ResponseStatusException(
        HttpStatus.UNAUTHORIZED, "Refresh token inválido ou expirado");
  }
}
