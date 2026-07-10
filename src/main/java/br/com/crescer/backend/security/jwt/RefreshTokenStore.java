package br.com.crescer.backend.security.jwt;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Whitelist de refresh tokens no Redis. Permite revogação real (logout, troca de senha) e rotação —
 * em vez de tokens stateless que não dá para invalidar (A07). Um índice reverso ({@code
 * refresh_user:<id>}) guarda os tokens de cada usuário para revogar todas as sessões de uma vez ao
 * trocar/redefinir a senha.
 */
@Component
public class RefreshTokenStore {

  private static final String PREFIX = "refresh:";
  private static final String USER_PREFIX = "refresh_user:";

  private final StringRedisTemplate redis;

  public RefreshTokenStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public void store(String token, UUID userId, Duration ttl) {
    redis.opsForValue().set(PREFIX + token, userId.toString(), ttl);
    String userKey = USER_PREFIX + userId;
    redis.opsForSet().add(userKey, token);
    // O índice acompanha a validade do token mais recente (renovado a cada emissão).
    redis.expire(userKey, ttl);
  }

  public Optional<UUID> findUser(String token) {
    return Optional.ofNullable(redis.opsForValue().get(PREFIX + token)).map(UUID::fromString);
  }

  public void revoke(String token) {
    findUser(token).ifPresent(userId -> redis.opsForSet().remove(USER_PREFIX + userId, token));
    redis.delete(PREFIX + token);
  }

  /** Revoga todas as sessões do usuário (troca/redefinição de senha) — invalida cada refresh. */
  public void revokeAllForUser(UUID userId) {
    String userKey = USER_PREFIX + userId;
    Set<String> tokens = redis.opsForSet().members(userKey);
    if (tokens != null) {
      tokens.forEach(token -> redis.delete(PREFIX + token));
    }
    redis.delete(userKey);
  }
}
