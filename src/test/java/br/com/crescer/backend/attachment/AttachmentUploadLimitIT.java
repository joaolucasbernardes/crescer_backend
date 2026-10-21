package br.com.crescer.backend.attachment;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.storage.InMemoryObjectStorage;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

/**
 * Teto do multipart no servidor real: o MockMvc não aplica o limite do Tomcat, então este teste
 * sobe a aplicação numa porta de verdade com o limite reduzido a 1 KB (só neste contexto) e
 * confirma que o excesso vira 413 com mensagem no envelope padrão — e não um 500 genérico.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.servlet.multipart.max-file-size=1KB",
      "spring.servlet.multipart.max-request-size=2KB"
    })
@Import({TestcontainersConfiguration.class, InMemoryObjectStorage.Config.class})
@DisplayName("Teto de upload no servidor real")
class AttachmentUploadLimitIT {

  private static final byte[] PDF_HEADER = "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII);

  @LocalServerPort private int port;
  @Autowired private ClinicRepository clinics;
  @Autowired private UserRepository users;
  @Autowired private PatientRepository patients;
  @Autowired private JwtEncoder encoder;

  private final HttpClient http = HttpClient.newHttpClient();
  private String token;
  private UUID patientId;

  // Clínica, admin e paciente novos; o token é assinado pela chave da própria aplicação, com os
  // mesmos claims que o login emite, e passa pela cadeia de segurança real.
  @BeforeEach
  void seed() {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    Clinic clinic = clinics.save(new Clinic("Clínica limite " + tag));
    User admin =
        users.save(
            new User(clinic, "Admin", "admin-" + tag + "@teste.local", "x", Set.of(Role.ADMIN)));
    patientId =
        patients
            .save(new Patient(clinic, "Paciente", LocalDate.of(2024, 1, 1), BiologicalSex.MALE))
            .getId();
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .issuedAt(now)
            .expiresAt(now.plus(5, ChronoUnit.MINUTES))
            .subject(admin.getId().toString())
            .claim("clinic_id", clinic.getId().toString())
            .claim("roles", List.of("ADMIN"))
            .build();
    token =
        encoder
            .encode(JwtEncoderParameters.from(JwsHeader.with(() -> "RS256").build(), claims))
            .getTokenValue();
  }

  // Caso de controle: dentro do limite o envio passa — prova que o 413 abaixo é do teto e não de
  // autenticação ou rota.
  @Test
  @DisplayName("arquivo dentro do limite → 201")
  void withinTheLimit() throws Exception {
    HttpResponse<String> response = upload(Arrays.copyOf(PDF_HEADER, 512));

    assertThat(response.statusCode()).isEqualTo(201);
  }

  // Valor-limite acima do teto: 413 com a mensagem do envelope padrão, nunca 500.
  @Test
  @DisplayName("arquivo acima do limite do multipart → 413 com mensagem (nunca 500)")
  void overTheLimit() throws Exception {
    HttpResponse<String> response = upload(Arrays.copyOf(PDF_HEADER, 1536));

    assertThat(response.statusCode()).isEqualTo(413);
    assertThat(response.body()).contains("Arquivo excede o tamanho máximo permitido.");
  }

  /** Monta o multipart à mão (campo "file") e envia com o token no cabeçalho Authorization. */
  private HttpResponse<String> upload(byte[] content) throws Exception {
    String boundary = "----crescer" + UUID.randomUUID();
    ByteArrayOutputStream body = new ByteArrayOutputStream();
    body.write(
        ("--"
                + boundary
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"laudo.pdf\""
                + "\r\nContent-Type: application/pdf\r\n\r\n")
            .getBytes(StandardCharsets.US_ASCII));
    body.write(content);
    body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.US_ASCII));

    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create(
                    "http://127.0.0.1:" + port + "/api/v1/patients/" + patientId + "/attachments"))
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
            .build();
    return http.send(request, HttpResponse.BodyHandlers.ofString());
  }
}
