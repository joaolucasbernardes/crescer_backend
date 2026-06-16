package br.com.crescer.backend.security.mfa;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/**
 * TOTP conforme RFC 6238 (HMAC-SHA1, janela de 30s, 6 dígitos) — compatível com Google
 * Authenticator e similares. Implementado localmente para não trazer uma dependência só por isto
 * (A03) e manter o cálculo auditável.
 */
@Service
public class TotpService {

  private static final int SECRET_BYTES = 20; // 160 bits, recomendação da RFC 4226
  private static final int DIGITS = 6;
  private static final long STEP_SECONDS = 30;
  // Aceita o passo anterior e o seguinte para tolerar pequeno desvio de relógio do dispositivo.
  private static final int WINDOW = 1;
  private static final int[] POW10 = {1, 10, 100, 1000, 10_000, 100_000, 1_000_000};

  private final SecureRandom random = new SecureRandom();

  /** Gera um novo segredo TOTP codificado em Base32. */
  public String generateSecret() {
    byte[] bytes = new byte[SECRET_BYTES];
    random.nextBytes(bytes);
    return Base32.encode(bytes);
  }

  /** Verifica o código informado contra o segredo, tolerando ±1 passo de tempo. */
  public boolean verify(String base32Secret, String code) {
    if (base32Secret == null || code == null || code.length() != DIGITS) {
      return false;
    }
    int provided;
    try {
      provided = Integer.parseInt(code);
    } catch (NumberFormatException e) {
      return false;
    }
    byte[] key = Base32.decode(base32Secret);
    long counter = System.currentTimeMillis() / 1000L / STEP_SECONDS;
    boolean match = false;
    // Percorre toda a janela mesmo após achar, para não vazar a posição por tempo de resposta.
    for (int offset = -WINDOW; offset <= WINDOW; offset++) {
      if (generate(key, counter + offset) == provided) {
        match = true;
      }
    }
    return match;
  }

  /** Monta a URI {@code otpauth://} que o app autenticador lê (via QR code no frontend). */
  public String otpauthUri(String accountLabel, String issuer, String base32Secret) {
    String label = encode(issuer + ":" + accountLabel);
    return "otpauth://totp/"
        + label
        + "?secret="
        + base32Secret
        + "&issuer="
        + encode(issuer)
        + "&algorithm=SHA1&digits="
        + DIGITS
        + "&period="
        + STEP_SECONDS;
  }

  private int generate(byte[] key, long counter) {
    byte[] data = new byte[8];
    long value = counter;
    for (int i = 7; i >= 0; i--) {
      data[i] = (byte) (value & 0xff);
      value >>= 8;
    }
    byte[] hash = hmacSha1(key, data);
    int offset = hash[hash.length - 1] & 0xf;
    int binary =
        ((hash[offset] & 0x7f) << 24)
            | ((hash[offset + 1] & 0xff) << 16)
            | ((hash[offset + 2] & 0xff) << 8)
            | (hash[offset + 3] & 0xff);
    return binary % POW10[DIGITS];
  }

  private static byte[] hmacSha1(byte[] key, byte[] data) {
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(key, "HmacSHA1"));
      return mac.doFinal(data);
    } catch (NoSuchAlgorithmException | InvalidKeyException e) {
      throw new IllegalStateException("Falha ao calcular HMAC-SHA1 para TOTP", e);
    }
  }

  private static String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8);
  }
}
