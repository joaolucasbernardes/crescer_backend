package br.com.crescer.backend.guardian.auth;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Whitelist de refresh tokens do responsável no Redis. Usa um namespace próprio ({@code
 * guardian_refresh:}), separado dos tokens clínicos: um refresh do app da família não é aceito no
 * fluxo do médico e vice-versa. Permite revogação real (logout) e rotação (A07).
 */
@Component
public class GuardianRefreshTokenStore {

  private static final String PREFIX = "guardian_refresh:";

  private final StringRedisTemplate redis;

  public GuardianRefreshTokenStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public void store(String token, UUID accountId, Duration ttl) {
    redis.opsForValue().set(PREFIX + token, accountId.toString(), ttl);
  }

  public Optional<UUID> findAccount(String token) {
    return Optional.ofNullable(redis.opsForValue().get(PREFIX + token)).map(UUID::fromString);
  }

  public void revoke(String token) {
    redis.delete(PREFIX + token);
  }
}
