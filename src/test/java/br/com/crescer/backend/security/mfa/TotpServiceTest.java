package br.com.crescer.backend.security.mfa;

import static org.assertj.core.api.Assertions.assertThat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

  private final TotpService totp = new TotpService();

  @Test
  void acceptsCodeGeneratedForCurrentTimeStep() throws Exception {
    String secret = totp.generateSecret();
    String code = currentCode(secret);

    assertThat(totp.verify(secret, code)).isTrue();
  }

  @Test
  void rejectsWrongCode() {
    String secret = totp.generateSecret();
    String wrong = "000000";

    // Garante que não estamos por acaso comparando com o código válido do momento.
    String valid = safeCurrentCode(secret);
    if (wrong.equals(valid)) {
      wrong = "111111";
    }

    assertThat(totp.verify(secret, wrong)).isFalse();
  }

  @Test
  void rejectsMalformedInput() {
    String secret = totp.generateSecret();

    assertThat(totp.verify(secret, null)).isFalse();
    assertThat(totp.verify(secret, "12345")).isFalse();
    assertThat(totp.verify(secret, "abcdef")).isFalse();
    assertThat(totp.verify(null, "123456")).isFalse();
  }

  @Test
  void generatesDistinctSecrets() {
    assertThat(totp.generateSecret()).isNotEqualTo(totp.generateSecret());
  }

  @Test
  void otpauthUriCarriesSecretAndIssuer() {
    String uri = totp.otpauthUri("medico@crescer.local", "Crescer", "ABCDEFGH");

    assertThat(uri)
        .startsWith("otpauth://totp/")
        .contains("secret=ABCDEFGH")
        .contains("issuer=Crescer")
        .contains("digits=6")
        .contains("period=30");
  }

  /** Recalcula o código atual a partir do segredo, reproduzindo o algoritmo RFC 6238. */
  private static String currentCode(String base32Secret) throws Exception {
    byte[] key = Base32.decode(base32Secret);
    long counter = System.currentTimeMillis() / 1000L / 30L;
    byte[] data = new byte[8];
    for (int i = 7; i >= 0; i--) {
      data[i] = (byte) (counter & 0xff);
      counter >>= 8;
    }
    Mac mac = Mac.getInstance("HmacSHA1");
    mac.init(new SecretKeySpec(key, "HmacSHA1"));
    byte[] hash = mac.doFinal(data);
    int offset = hash[hash.length - 1] & 0xf;
    int binary =
        ((hash[offset] & 0x7f) << 24)
            | ((hash[offset + 1] & 0xff) << 16)
            | ((hash[offset + 2] & 0xff) << 8)
            | (hash[offset + 3] & 0xff);
    return String.format("%06d", binary % 1_000_000);
  }

  private static String safeCurrentCode(String base32Secret) {
    try {
      return currentCode(base32Secret);
    } catch (Exception e) {
      return "";
    }
  }
}
