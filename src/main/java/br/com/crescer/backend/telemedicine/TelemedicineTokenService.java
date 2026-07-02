package br.com.crescer.backend.telemedicine;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Emite o token de acesso do LiveKit para uma sala específica (JWT HS256 assinado com o segredo da
 * API, que vive só no ambiente — P-04). O grant {@code video.roomJoin} é restrito a <b>uma</b>
 * sala: o participante nunca alcança a sala de outra consulta (P-06/IDOR). Validade curta.
 */
@Service
@EnableConfigurationProperties(TelemedicineProperties.class)
public class TelemedicineTokenService {

  private final TelemedicineProperties props;

  public TelemedicineTokenService(TelemedicineProperties props) {
    this.props = props;
  }

  /** URL do servidor de mídia que o cliente usa para conectar. */
  public String serverUrl() {
    return props.getServerUrl();
  }

  /**
   * Token de participante para entrar em {@code room} com a identidade e o nome dados. Pode
   * publicar e assinar mídia (consulta é bidirecional), mas só nesta sala.
   */
  public String mint(String identity, String displayName, String room) {
    Instant now = Instant.now();
    JWTClaimsSet claims =
        new JWTClaimsSet.Builder()
            .issuer(props.getApiKey())
            .subject(identity)
            .claim("name", displayName)
            .claim(
                "video",
                Map.of(
                    "room", room,
                    "roomJoin", true,
                    "canPublish", true,
                    "canSubscribe", true))
            .issueTime(Date.from(now))
            .notBeforeTime(Date.from(now))
            .expirationTime(Date.from(now.plus(props.getTokenTtl())))
            .build();
    try {
      JWSSigner signer = new MACSigner(props.getApiSecret().getBytes(StandardCharsets.UTF_8));
      SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
      jwt.sign(signer);
      return jwt.serialize();
    } catch (JOSEException e) {
      // Falha ao assinar (ex.: segredo curto) — falhar fechado, sem vazar detalhe (P-07).
      throw new ResponseStatusException(
          HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível preparar o acesso à sala.", e);
    }
  }
}
