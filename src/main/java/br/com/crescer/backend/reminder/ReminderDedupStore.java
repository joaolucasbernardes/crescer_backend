package br.com.crescer.backend.reminder;

import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Deduplicação de lembretes no Redis: garante que cada aviso saia uma vez por janela. Usa {@code
 * SETNX} com expiração — a primeira chamada grava e libera o envio; as seguintes, dentro da janela,
 * são ignoradas. Assim o job pode rodar todo dia sem inundar o responsável.
 */
@Component
public class ReminderDedupStore {

  private static final String PREFIX = "reminder:";

  private final StringRedisTemplate redis;

  public ReminderDedupStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  /** Verdadeiro só na primeira vez dentro da janela — quando é verdadeiro, deve-se enviar. */
  public boolean markIfFirst(String key, Duration ttl) {
    Boolean first = redis.opsForValue().setIfAbsent(PREFIX + key, "1", ttl);
    return Boolean.TRUE.equals(first);
  }
}
