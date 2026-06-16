package br.com.crescer.backend.auth;

import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Limite de tentativas de login por origem (janela fixa no Redis), para conter força bruta (A07).
 */
@Component
public class LoginRateLimiter {

  private static final String PREFIX = "login_attempts:";
  private static final int MAX_ATTEMPTS = 10;
  private static final Duration WINDOW = Duration.ofMinutes(1);

  private final StringRedisTemplate redis;

  public LoginRateLimiter(StringRedisTemplate redis) {
    this.redis = redis;
  }

  /** Conta a tentativa e bloqueia (429) ao exceder o limite na janela. */
  public void check(String clientIp) {
    String key = PREFIX + clientIp;
    Long attempts = redis.opsForValue().increment(key);
    if (attempts != null && attempts == 1L) {
      redis.expire(key, WINDOW);
    }
    if (attempts != null && attempts > MAX_ATTEMPTS) {
      throw new ResponseStatusException(
          HttpStatus.TOO_MANY_REQUESTS, "Muitas tentativas. Tente novamente em instantes.");
    }
  }
}
