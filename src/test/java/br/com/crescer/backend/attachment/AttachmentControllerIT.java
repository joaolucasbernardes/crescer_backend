package br.com.crescer.backend.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.crescer.backend.TestcontainersConfiguration;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.doctor.PatientDoctorLink;
import br.com.crescer.backend.doctor.PatientDoctorLinkRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.storage.InMemoryObjectStorage;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * API de anexos ponta a ponta na camada HTTP (Spring completo + PostgreSQL real via
 * Testcontainers): matriz de autorização por papel e vínculo (A01/P-06), isolamento entre clínicas
 * (IDOR), ciclo de vida e cabeçalhos de segurança do download. O storage é trocado por um em
 * memória para o teste não depender do RustFS.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, InMemoryObjectStorage.Config.class})
@DisplayName("API de anexos (/api/v1/patients/{id}/attachments)")
class AttachmentControllerIT {

  private static final byte[] PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes();
  private static final byte[] MP4 = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'};

  @Autowired private MockMvc mvc;
  @Autowired private ClinicRepository clinics;
  @Autowired private UserRepository users;
  @Autowired private PatientRepository patients;
  @Autowired private PatientDoctorLinkRepository links;
  @Autowired private InMemoryObjectStorage storage;

  // Cenário montado a cada teste (dados novos, sem depender da ordem de execução):
  // clínica A com a paciente, o médico vinculado a ela, outro médico sem vínculo, admin e
  // secretária; clínica B com o próprio admin.
  private Clinic clinicA;
  private Clinic clinicB;
  private Patient patient;
  private User linkedDoctor;
  private User otherDoctor;
  private User adminA;
  private User secretary;
  private User adminB;

  @BeforeEach
  void seed() {
    storage.clear();
    String tag = UUID.randomUUID().toString().substring(0, 8);
    clinicA = clinics.save(new Clinic("Clínica A " + tag));
    clinicB = clinics.save(new Clinic("Clínica B " + tag));
    linkedDoctor = user(clinicA, "medico-vinculado", tag, Role.MEDICO);
    otherDoctor = user(clinicA, "medico-sem-vinculo", tag, Role.MEDICO);
    adminA = user(clinicA, "admin-a", tag, Role.ADMIN);
    secretary = user(clinicA, "secretaria", tag, Role.SECRETARIA);
    adminB = user(clinicB, "admin-b", tag, Role.ADMIN);
    patient =
        patients.save(
            new Patient(clinicA, "Sofia Teste", LocalDate.of(2025, 5, 10), BiologicalSex.FEMALE));
    links.save(new PatientDoctorLink(clinicA, patient, linkedDoctor, Instant.now(), null));
  }

  // ---------------------------------------------------------------------------------------------
  // Matriz de autorização (tabela de decisão papel × vínculo × clínica) sobre a listagem:
  // quem pode ver recebe 200; médico sem vínculo e outra clínica recebem 404 (não revela que a
  // paciente existe); responsável (app da família) é barrado no gate de papel (403).
  // ---------------------------------------------------------------------------------------------
  enum Actor {
    ADMIN_DA_CLINICA(200),
    SECRETARIA_DA_CLINICA(200),
    MEDICO_VINCULADO(200),
    MEDICO_SEM_VINCULO(404),
    ADMIN_DE_OUTRA_CLINICA(404),
    RESPONSAVEL(403);

    final int expectedStatus;

    Actor(int expectedStatus) {
      this.expectedStatus = expectedStatus;
    }
  }

  @Nested
  @DisplayName("Autorização")
  class Authorization {

    @ParameterizedTest(name = "{0}")
    @EnumSource(Actor.class)
    @DisplayName("listar anexos respeita papel, vínculo e clínica")
    void listRespectsRoleLinkAndClinic(Actor actor) throws Exception {
      mvc.perform(get(base()).with(as(actor))).andExpect(status().is(actor.expectedStatus));
    }

    @Test
    @DisplayName("sem token → 401")
    void anonymousIsUnauthorized() throws Exception {
      mvc.perform(get(base())).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("médico sem vínculo não envia anexo para a paciente → 404 e nada é gravado")
    void unlinkedDoctorCannotUpload() throws Exception {
      mvc.perform(multipart(base()).file(pdf("laudo.pdf")).with(as(Actor.MEDICO_SEM_VINCULO)))
          .andExpect(status().isNotFound());
      assertThat(storage.size()).isZero();
    }
  }

  // ---------------------------------------------------------------------------------------------
  // IDOR: com o id de um anexo real em mãos, quem está fora do escopo não baixa nem exclui —
  // e o objeto continua intacto no storage.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Isolamento (IDOR)")
  class Isolation {

    @ParameterizedTest(name = "{0} não baixa nem exclui um anexo existente")
    @EnumSource(
        value = Actor.class,
        names = {"MEDICO_SEM_VINCULO", "ADMIN_DE_OUTRA_CLINICA"})
    void outsidersCannotReachAnExistingAttachment(Actor actor) throws Exception {
      String id = uploadAs(Actor.MEDICO_VINCULADO, pdf("laudo.pdf"));

      mvc.perform(get(base() + "/" + id + "/content").with(as(actor)))
          .andExpect(status().isNotFound());
      mvc.perform(delete(base() + "/" + id).with(as(actor))).andExpect(status().isNotFound());

      assertThat(storage.size()).isEqualTo(1);
    }

    @Test
    @DisplayName("anexo pedido sob outro paciente da mesma clínica → 404")
    void attachmentUnderAnotherPatient() throws Exception {
      String id = uploadAs(Actor.ADMIN_DA_CLINICA, pdf("laudo.pdf"));
      Patient sibling =
          patients.save(
              new Patient(clinicA, "Irmão", LocalDate.of(2023, 1, 1), BiologicalSex.MALE));

      mvc.perform(
              get("/api/v1/patients/" + sibling.getId() + "/attachments/" + id + "/content")
                  .with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(status().isNotFound());
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Ciclo de vida completo pelo médico vinculado: envio, listagem, download íntegro com os
  // cabeçalhos de segurança, exclusão e 404 depois de excluído.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Ciclo de vida")
  class Lifecycle {

    @Test
    @DisplayName("enviar → listar → baixar → excluir")
    void fullLifecycle() throws Exception {
      // Envio: 201 com Location apontando para o recurso e os metadados no corpo.
      MvcResult created =
          mvc.perform(multipart(base()).file(pdf("laudo.pdf")).with(as(Actor.MEDICO_VINCULADO)))
              .andExpect(status().isCreated())
              .andExpect(header().string("Location", startsWith(base())))
              .andExpect(jsonPath("$.fileName").value("laudo.pdf"))
              .andExpect(jsonPath("$.contentType").value("application/pdf"))
              .andExpect(jsonPath("$.sizeBytes").value(PDF.length))
              .andReturn();
      String id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

      // Listagem: o anexo aparece para o médico vinculado.
      mvc.perform(get(base()).with(as(Actor.MEDICO_VINCULADO)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$[0].id").value(id));

      // Download: bytes íntegros, sempre como anexo (nunca inline) e sem sniffing de tipo.
      MvcResult downloaded =
          mvc.perform(get(base() + "/" + id + "/content").with(as(Actor.MEDICO_VINCULADO)))
              .andExpect(status().isOk())
              .andExpect(header().string("Content-Type", "application/pdf"))
              .andExpect(
                  header()
                      .string(
                          "Content-Disposition", startsWith("attachment; filename=\"laudo.pdf\"")))
              .andExpect(header().string("X-Content-Type-Options", "nosniff"))
              .andExpect(header().longValue("Content-Length", PDF.length))
              .andReturn();
      assertThat(downloaded.getResponse().getContentAsByteArray()).isEqualTo(PDF);

      // Exclusão: 204, some do storage e o download passa a ser 404.
      mvc.perform(delete(base() + "/" + id).with(as(Actor.MEDICO_VINCULADO)))
          .andExpect(status().isNoContent());
      assertThat(storage.size()).isZero();
      mvc.perform(get(base() + "/" + id + "/content").with(as(Actor.MEDICO_VINCULADO)))
          .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("vídeo MP4 é aceito e devolvido com o tipo de vídeo")
    void acceptsVideo() throws Exception {
      MockMultipartFile video = new MockMultipartFile("file", "crise.mp4", "video/mp4", MP4);

      String id = uploadAs(Actor.SECRETARIA_DA_CLINICA, video);

      mvc.perform(get(base() + "/" + id + "/content").with(as(Actor.MEDICO_VINCULADO)))
          .andExpect(status().isOk())
          .andExpect(header().string("Content-Type", "video/mp4"));
    }

    @Test
    @DisplayName("nome com acento sai no Content-Disposition codificado (RFC 5987)")
    void nonAsciiFileNameIsEncoded() throws Exception {
      String id = uploadAs(Actor.ADMIN_DA_CLINICA, pdf("Relatório de crescimento.pdf"));

      mvc.perform(get(base() + "/" + id + "/content").with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(status().isOk())
          .andExpect(
              header()
                  .string(
                      "Content-Disposition", containsString("filename*=UTF-8''Relat%C3%B3rio")));
    }

    @Test
    @DisplayName("path traversal no nome enviado é neutralizado na resposta e no download")
    void pathTraversalInFileName() throws Exception {
      String id = uploadAs(Actor.ADMIN_DA_CLINICA, pdf("../../etc/passwd.pdf"));

      mvc.perform(get(base()).with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(jsonPath("$[0].fileName").value("passwd.pdf"));
      mvc.perform(get(base() + "/" + id + "/content").with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(
              header()
                  .string(
                      "Content-Disposition", startsWith("attachment; filename=\"passwd.pdf\"")));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Validação de entrada pela API: o erro chega no envelope padrão { "message": ... } com o
  // status correto, e nada é gravado.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Validação de entrada")
  class InputValidation {

    @Test
    @DisplayName("HTML disfarçado de PDF → 415 com mensagem, nada gravado")
    void spoofedPdf() throws Exception {
      MockMultipartFile fake =
          new MockMultipartFile(
              "file", "laudo.pdf", "application/pdf", "<script>alert(1)</script>".getBytes());

      mvc.perform(multipart(base()).file(fake).with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(status().isUnsupportedMediaType())
          .andExpect(
              jsonPath("$.message")
                  .value("O conteúdo do arquivo não corresponde ao tipo informado."));
      assertThat(storage.size()).isZero();
    }

    @Test
    @DisplayName("SVG (vetor de XSS armazenado) → 415")
    void svgIsRejected() throws Exception {
      MockMultipartFile svg =
          new MockMultipartFile("file", "a.svg", "image/svg+xml", "<svg onload=1/>".getBytes());

      mvc.perform(multipart(base()).file(svg).with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(status().isUnsupportedMediaType())
          .andExpect(jsonPath("$.message").exists());
      assertThat(storage.size()).isZero();
    }

    @Test
    @DisplayName("requisição sem o campo \"file\" → 400 (nunca 500)")
    void missingFilePart() throws Exception {
      mvc.perform(
              multipart(base())
                  .file(new MockMultipartFile("outro", "a.pdf", "application/pdf", PDF))
                  .with(as(Actor.ADMIN_DA_CLINICA)))
          .andExpect(status().isBadRequest());
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Utilitários: token por ator (papéis + clínica no JWT, como o login emite), envio e base.
  // ---------------------------------------------------------------------------------------------

  private JwtRequestPostProcessor as(Actor actor) {
    return switch (actor) {
      case ADMIN_DA_CLINICA -> token(adminA, clinicA, Role.ADMIN);
      case SECRETARIA_DA_CLINICA -> token(secretary, clinicA, Role.SECRETARIA);
      case MEDICO_VINCULADO -> token(linkedDoctor, clinicA, Role.MEDICO);
      case MEDICO_SEM_VINCULO -> token(otherDoctor, clinicA, Role.MEDICO);
      case ADMIN_DE_OUTRA_CLINICA -> token(adminB, clinicB, Role.ADMIN);
        // O token do responsável não carrega clínica (autorização é por vínculo com a criança).
      case RESPONSAVEL ->
          jwt()
              .jwt(
                  b ->
                      b.subject(UUID.randomUUID().toString())
                          .claim("roles", List.of("RESPONSAVEL")))
              .authorities(new SimpleGrantedAuthority("ROLE_RESPONSAVEL"));
    };
  }

  private static JwtRequestPostProcessor token(User user, Clinic clinic, Role role) {
    return jwt()
        .jwt(
            b ->
                b.subject(user.getId().toString())
                    .claim("roles", List.of(role.name()))
                    .claim("clinic_id", clinic.getId().toString()))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role.name()));
  }

  private String uploadAs(Actor actor, MockMultipartFile file) throws Exception {
    MvcResult result =
        mvc.perform(multipart(base()).file(file).with(as(actor)))
            .andExpect(status().isCreated())
            .andReturn();
    return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
  }

  private User user(Clinic clinic, String name, String tag, Role role) {
    return users.save(new User(clinic, name, name + "-" + tag + "@teste.local", "x", Set.of(role)));
  }

  private String base() {
    return "/api/v1/patients/" + patient.getId() + "/attachments";
  }

  private static MockMultipartFile pdf(String name) {
    return new MockMultipartFile("file", name, "application/pdf", PDF);
  }
}
