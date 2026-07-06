package br.com.crescer.backend.telemedicine;

import static org.assertj.core.api.Assertions.assertThat;

import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * O token do LiveKit precisa ser assinado corretamente e restrito a UMA sala — é o que impede um
 * participante de alcançar a consulta de outra pessoa (P-06/IDOR).
 */
class TelemedicineTokenServiceTest {

  private static final String API_KEY = "devkey";
  private static final String API_SECRET = "0123456789abcdef0123456789abcdef"; // 256 bits p/ HS256

  private TelemedicineTokenService tokenService() {
    TelemedicineProperties props = new TelemedicineProperties();
    props.setServerUrl("wss://media.local");
    props.setApiKey(API_KEY);
    props.setApiSecret(API_SECRET);
    return new TelemedicineTokenService(props);
  }

  /** Serviço sem URL fixa: a URL do servidor é derivada da requisição. */
  private TelemedicineTokenService derivingTokenService() {
    TelemedicineProperties props = new TelemedicineProperties();
    props.setServerUrl("");
    props.setApiKey(API_KEY);
    props.setApiSecret(API_SECRET);
    return new TelemedicineTokenService(props);
  }

  private void bindRequest(String serverName, String forwardedProto) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setServerName(serverName);
    if (forwardedProto != null) {
      request.addHeader("X-Forwarded-Proto", forwardedProto);
    }
    RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
  }

  @AfterEach
  void clearRequest() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void mintsASignedTokenScopedToOneRoom() throws Exception {
    String token = tokenService().mint("doctor-1", "Dra. Marta", "tc-room-a");

    SignedJWT jwt = SignedJWT.parse(token);
    assertThat(jwt.verify(new MACVerifier(API_SECRET.getBytes(StandardCharsets.UTF_8)))).isTrue();

    JWTClaimsSet claims = jwt.getJWTClaimsSet();
    assertThat(claims.getIssuer()).isEqualTo(API_KEY);
    assertThat(claims.getSubject()).isEqualTo("doctor-1");
    assertThat(claims.getStringClaim("name")).isEqualTo("Dra. Marta");
    assertThat(claims.getExpirationTime().toInstant()).isAfter(Instant.now());

    @SuppressWarnings("unchecked")
    Map<String, Object> video = (Map<String, Object>) claims.getClaim("video");
    assertThat(video.get("room")).isEqualTo("tc-room-a");
    assertThat(video.get("roomJoin")).isEqualTo(Boolean.TRUE);
    assertThat(video.get("canPublish")).isEqualTo(Boolean.TRUE);
  }

  @Test
  void serverUrlComesFromConfigurationWhenFixed() {
    bindRequest("192.168.0.10", "https"); // mesmo com requisição, a URL fixa tem prioridade
    assertThat(tokenService().serverUrl()).isEqualTo("wss://media.local");
  }

  @Test
  void serverUrlDerivesPlainWsForHttpAccess() {
    bindRequest("localhost", null); // desktop em localhost (sem X-Forwarded-Proto)
    assertThat(derivingTokenService().serverUrl()).isEqualTo("ws://localhost:7880");
  }

  @Test
  void serverUrlDerivesSecureWssForHttpsAccess() {
    bindRequest("192.168.100.196", "https"); // celular na LAN via HTTPS
    assertThat(derivingTokenService().serverUrl()).isEqualTo("wss://192.168.100.196:7443");
  }
}
