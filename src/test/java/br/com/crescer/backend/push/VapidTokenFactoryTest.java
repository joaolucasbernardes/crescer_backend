package br.com.crescer.backend.push;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import java.security.KeyPair;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Date;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * O token VAPID (RFC 8292) precisa ser um ES256 verificável pela chave pública anunciada, com
 * audiência (origem do serviço de push), contato e expiração corretos — e ser reaproveitado
 * enquanto vale (assinar a cada envio seria desperdício).
 */
class VapidTokenFactoryTest {

  private static final Base64.Encoder B64E = Base64.getUrlEncoder().withoutPadding();
  private static final String AUDIENCE = "https://fcm.googleapis.com";

  private final Clock clock = Clock.fixed(Instant.parse("2026-07-15T12:00:00Z"), ZoneOffset.UTC);

  private KeyPair keys;
  private PushProperties props;
  private VapidTokenFactory factory;

  @BeforeEach
  void setUp() throws Exception {
    keys = WebPushCrypto.generateKeyPair();
    props = new PushProperties();
    props.setVapidPublicKey(
        B64E.encodeToString(WebPushCrypto.encodePublicKey((ECPublicKey) keys.getPublic())));
    props.setVapidPrivateKey(B64E.encodeToString(privateScalar((ECPrivateKey) keys.getPrivate())));
    props.setSubject("mailto:contato@crescer.local");
    factory = new VapidTokenFactory(props, clock);
  }

  @Test
  void signsVerifiableTokenWithExpectedClaims() throws Exception {
    String header = factory.authorizationHeader(AUDIENCE);

    assertThat(header).startsWith("vapid t=").contains(", k=" + props.getVapidPublicKey());
    SignedJWT jwt = SignedJWT.parse(tokenOf(header));
    assertThat(jwt.verify(new ECDSAVerifier((ECPublicKey) keys.getPublic()))).isTrue();
    assertThat(jwt.getJWTClaimsSet().getAudience()).containsExactly(AUDIENCE);
    assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo("mailto:contato@crescer.local");
    assertThat(jwt.getJWTClaimsSet().getExpirationTime())
        .isEqualTo(Date.from(Instant.parse("2026-07-16T00:00:00Z")));
  }

  @Test
  void reusesTokenWhileValidAndSeparatesAudiences() {
    String first = factory.authorizationHeader(AUDIENCE);
    String second = factory.authorizationHeader(AUDIENCE);
    String other = factory.authorizationHeader("https://web.push.apple.com");

    assertThat(second).isEqualTo(first);
    assertThat(other).isNotEqualTo(first);
  }

  private static String tokenOf(String header) {
    return header.substring("vapid t=".length(), header.indexOf(", k="));
  }

  /** Escalar da chave privada em exatamente 32 bytes (o formato bruto que o config espera). */
  private static byte[] privateScalar(ECPrivateKey key) {
    byte[] raw = key.getS().toByteArray();
    byte[] fixed = new byte[32];
    int start = raw.length > 32 ? raw.length - 32 : 0;
    int length = Math.min(raw.length, 32);
    System.arraycopy(raw, start, fixed, 32 - length, length);
    return fixed;
  }
}
