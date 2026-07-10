package br.com.crescer.backend.auth.password;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Tokens de redefinição de senha no Redis, com expiração curta e uso único. O token opaco mapeia
 * para o id do usuário; {@link #consume(String)} lê e apaga atomicamente (GETDEL), de modo que um
 * mesmo link não redefine a senha duas vezes (A07).
 */
@Component
public class PasswordResetTokenStore {

  private static final String PREFIX = "pwd_reset:";

  private final StringRedisTemplate redis;

  public PasswordResetTokenStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  public void store(String token, UUID userId, Duration ttl) {
    redis.opsForValue().set(PREFIX + token, userId.toString(), ttl);
  }

  /** Uso único: devolve o usuário e invalida o token no mesmo passo. */
  public Optional<UUID> consume(String token) {
    String userId = redis.opsForValue().getAndDelete(PREFIX + token);
    return Optional.ofNullable(userId).map(UUID::fromString);
  }
}
