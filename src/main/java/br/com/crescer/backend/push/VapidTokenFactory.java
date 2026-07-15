package br.com.crescer.backend.push;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.GeneralSecurityException;
import java.security.interfaces.ECPrivateKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Autenticação VAPID (RFC 8292): um JWT ES256 assinado com a chave privada do servidor, por origem
 * de serviço de push. O token identifica este servidor perante o serviço (anti-abuso) e é exigido
 * junto de cada envio. Cacheado por audiência — assinar a cada mensagem seria desperdício.
 */
@Component
@EnableConfigurationProperties(PushProperties.class)
public class VapidTokenFactory {

  /** Validade do token (o RFC limita a 24h). */
  private static final Duration TOKEN_TTL = Duration.ofHours(12);

  /** Renova com folga antes de expirar, para nunca enviar com token no limite. */
  private static final Duration RENEW_BEFORE = Duration.ofHours(1);

  private final PushProperties props;
  private final Clock clock;
  private final Map<String, CachedToken> cache = new ConcurrentHashMap<>();

  public VapidTokenFactory(PushProperties props, Clock clock) {
    this.props = props;
    this.clock = clock;
  }

  /** Valor do header {@code Authorization} para enviar à origem (esquema {@code vapid}). */
  public String authorizationHeader(String audience) {
    CachedToken token =
        cache.compute(
            audience,
            (aud, current) -> {
              Instant now = clock.instant();
              if (current != null && now.isBefore(current.renewAfter())) {
                return current;
              }
              return sign(aud, now);
            });
    return "vapid t=" + token.value() + ", k=" + props.getVapidPublicKey();
  }

  private CachedToken sign(String audience, Instant now) {
    try {
      ECPrivateKey key =
          WebPushCrypto.decodePrivateKey(Base64.getUrlDecoder().decode(props.getVapidPrivateKey()));
      JWTClaimsSet claims =
          new JWTClaimsSet.Builder()
              .audience(audience)
              .subject(props.getSubject())
              .expirationTime(Date.from(now.plus(TOKEN_TTL)))
              .build();
      SignedJWT jwt =
          new SignedJWT(
              new JWSHeader.Builder(JWSAlgorithm.ES256).type(JOSEObjectType.JWT).build(), claims);
      jwt.sign(new ECDSASigner(key));
      return new CachedToken(jwt.serialize(), now.plus(TOKEN_TTL).minus(RENEW_BEFORE));
    } catch (JOSEException | GeneralSecurityException | IllegalArgumentException e) {
      throw new IllegalStateException(
          "Chave privada VAPID inválida; confira CRESCER_PUSH_VAPID_PRIVATE_KEY.", e);
    }
  }

  private record CachedToken(String value, Instant renewAfter) {}
}
