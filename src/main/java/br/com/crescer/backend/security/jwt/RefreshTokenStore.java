package br.com.crescer.backend.security.jwt;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Whitelist de refresh tokens no Redis. Permite revogação real (logout, troca de senha) e rotação —
 * em vez de tokens stateless que não dá para invalidar (A07).
 */
@Component
public class RefreshTokenStore {

  private static final String PREFIX = "refresh:";

  private final StringRedisTemplate redis;

  public RefreshTokenStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public void store(String token, UUID userId, Duration ttl) {
    redis.opsForValue().set(PREFIX + token, userId.toString(), ttl);
  }

  public Optional<UUID> findUser(String token) {
    return Optional.ofNullable(redis.opsForValue().get(PREFIX + token)).map(UUID::fromString);
  }

  public void revoke(String token) {
    redis.delete(PREFIX + token);
  }
}
