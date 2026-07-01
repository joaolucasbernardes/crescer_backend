package br.com.crescer.backend.guardian.auth;

import br.com.crescer.backend.security.jwt.JwtProperties;
import br.com.crescer.backend.security.jwt.TokenPair;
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

/**
 * Emite e rotaciona tokens do responsável, reaproveitando o encoder JWT (RS256) e a validade
 * configurada. O access token carrega o papel {@code RESPONSAVEL} e, de propósito, <b>não</b> leva
 * {@code clinic_id}: o responsável não enxerga a clínica inteira — a autorização é por vínculo
 * (P-06). O claim {@code typ=guardian} marca a origem, separando-o dos tokens clínicos.
 */
@Service
public class GuardianTokenService {

  /** Papel do responsável no token; mapeado para a authority {@code ROLE_RESPONSAVEL}. */
  public static final String GUARDIAN_ROLE = "RESPONSAVEL";

  private final JwtEncoder encoder;
  private final JwtProperties props;
  private final GuardianRefreshTokenStore refreshStore;
  private final GuardianAccountRepository accounts;
  private final SecureRandom random = new SecureRandom();

  public GuardianTokenService(
      JwtEncoder encoder,
      JwtProperties props,
      GuardianRefreshTokenStore refreshStore,
      GuardianAccountRepository accounts) {
    this.encoder = encoder;
    this.props = props;
    this.refreshStore = refreshStore;
    this.accounts = accounts;
  }

  /** Emite um novo par de tokens para a conta do responsável. */
  public TokenPair issue(GuardianAccount account) {
    Instant now = Instant.now();

    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuer(props.getIssuer())
            .issuedAt(now)
            .expiresAt(now.plus(props.getAccessTtl()))
            .subject(account.getId().toString())
            .claim("email", account.getEmail())
            .claim("roles", List.of(GUARDIAN_ROLE))
            .claim("typ", "guardian")
            .build();

    String accessToken =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(() -> "RS256").build(), claims))
            .getTokenValue();

    String refreshToken = newRefreshToken();
    refreshStore.store(refreshToken, account.getId(), props.getRefreshTtl());

    return new TokenPair(accessToken, refreshToken, props.getAccessTtl().toSeconds());
  }

  /** Valida e rotaciona o refresh token, emitindo um novo par. */
  public TokenPair refresh(String refreshToken) {
    UUID accountId =
        refreshStore.findAccount(refreshToken).orElseThrow(GuardianTokenService::invalidRefresh);
    // Rotação: o refresh usado é invalidado imediatamente.
    refreshStore.revoke(refreshToken);
    GuardianAccount account =
        accounts
            .findById(accountId)
            .filter(GuardianAccount::isEnabled)
            .orElseThrow(GuardianTokenService::invalidRefresh);
    return issue(account);
  }

  /** Revoga um refresh token (logout). */
  public void revoke(String refreshToken) {
    refreshStore.revoke(refreshToken);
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
