package br.com.crescer.backend.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.attachment.dto.AttachmentResponse;
import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.tenant.TenantContext;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Regras do upload e do acesso a anexos clínicos (A01/A05, P-06), no nível do serviço — sem banco
 * nem storage reais (dublês do Mockito). Organizado por técnica de teste: partição de equivalência
 * dos tipos, valor-limite dos tamanhos, casos negativos de conteúdo, sanitização do nome, escopo de
 * acesso e falhas de E/S.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AttachmentService")
class AttachmentServiceTest {

  @Mock private AttachmentRepository attachments;
  @Mock private PatientAccessService patientAccess;
  @Mock private ClinicRepository clinics;
  @Mock private ObjectStorage storage;
  @InjectMocks private AttachmentService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID UPLOADER = UUID.randomUUID();
  private static final long MB = 1024L * 1024;

  // Assinaturas reais (magic bytes) de cada formato aceito.
  private static final byte[] PDF = bytes('%', 'P', 'D', 'F', '-', '1', '.', '7');
  private static final byte[] PNG = bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);
  private static final byte[] JPEG = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0, 0x10);
  private static final byte[] WEBP = bytes('R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'E', 'B', 'P');
  private static final byte[] MP4 = bytes(0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm');
  private static final byte[] MOV = bytes(0, 0, 0, 0x14, 'f', 't', 'y', 'p', 'q', 't', ' ', ' ');
  private static final byte[] WEBM = bytes(0x1A, 0x45, 0xDF, 0xA3, 0x9F, 0x42, 0x86, 0x81);

  // Limpa o tenant entre os testes: o contexto da clínica é estático (ThreadLocal).
  @AfterEach
  void clearTenant() {
    TenantContext.clear();
  }

  // ---------------------------------------------------------------------------------------------
  // Partição de equivalência — classe válida: todo tipo permitido com conteúdo real coerente é
  // gravado no storage com a extensão canônica e o content-type declarado.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Tipos aceitos")
  class AcceptedTypes {

    static Stream<Arguments> acceptedFiles() {
      return Stream.of(
          Arguments.of("application/pdf", "laudo.pdf", PDF, ".pdf"),
          Arguments.of("image/png", "exame.png", PNG, ".png"),
          Arguments.of("image/jpeg", "foto.jpg", JPEG, ".jpg"),
          Arguments.of("image/webp", "foto.webp", WEBP, ".webp"),
          Arguments.of("video/mp4", "crise.mp4", MP4, ".mp4"),
          Arguments.of("video/quicktime", "iphone.mov", MOV, ".mov"),
          Arguments.of("video/webm", "gravacao.webm", WEBM, ".webm"));
    }

    @ParameterizedTest(name = "{0} ({1}) é gravado como {3}")
    @MethodSource("acceptedFiles")
    @DisplayName("grava cada tipo permitido com a extensão canônica")
    void storesEachAllowedType(String type, String name, byte[] content, String extension) {
      givenValidUpload();
      MultipartFile file = new MockMultipartFile("file", name, type, content);

      AttachmentResponse response = service.upload(PATIENT, file, UPLOADER);

      // A resposta reflete o arquivo; o storage recebe exatamente os bytes enviados.
      assertThat(response.fileName()).isEqualTo(name);
      assertThat(response.contentType()).isEqualTo(type);
      assertThat(response.sizeBytes()).isEqualTo(content.length);
      assertThat(storedBytes(extension, type)).isEqualTo(content);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Partição de equivalência — classes inválidas: tipo fora da lista, sem tipo, ou conteúdo que
  // não bate com o tipo declarado (extensão/MIME falsificados). Nada pode chegar ao storage.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Tipos e conteúdos recusados")
  class RejectedTypes {

    // Tipos perigosos ou não suportados: SVG/HTML viram XSS armazenado se servidos; executável e
    // binário genérico não têm uso clínico; GIF/HEIC/AVI não estão na lista permitida.
    @ParameterizedTest(name = "{0} → 415")
    @ValueSource(
        strings = {
          "text/plain",
          "text/html",
          "image/svg+xml",
          "image/gif",
          "image/heic",
          "application/zip",
          "application/x-msdownload",
          "application/octet-stream",
          "video/x-msvideo"
        })
    @DisplayName("recusa tipos fora da lista permitida")
    void rejectsDisallowedTypes(String type) {
      givenPatientAccessible();
      MultipartFile file = new MockMultipartFile("file", "arquivo", type, PDF);

      assertStatus(
          () -> service.upload(PATIENT, file, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      verifyNothingStored();
    }

    @ParameterizedTest(name = "sem content-type → 415")
    @NullSource
    @DisplayName("recusa arquivo sem tipo declarado")
    void rejectsMissingContentType(String type) {
      givenPatientAccessible();
      MultipartFile file = new MockMultipartFile("file", "laudo.pdf", type, PDF);

      assertStatus(
          () -> service.upload(PATIENT, file, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      verifyNothingStored();
    }

    // Conteúdo real de um formato declarado como outro — a defesa contra renomear um arquivo
    // malicioso (ex.: HTML com script declarado como PDF).
    static Stream<Arguments> spoofedFiles() {
      return Stream.of(
          Arguments.of("application/pdf", PNG, "PNG declarado como PDF"),
          Arguments.of("application/pdf", "<html><script>".getBytes(), "HTML declarado como PDF"),
          Arguments.of("image/png", JPEG, "JPEG declarado como PNG"),
          Arguments.of("image/jpeg", PDF, "PDF declarado como JPEG"),
          Arguments.of(
              "image/webp",
              bytes('R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'A', 'V', 'E'),
              "WAV (RIFF) declarado como WebP"),
          Arguments.of("video/mp4", WEBM, "WebM declarado como MP4"),
          Arguments.of("video/quicktime", PDF, "PDF declarado como MOV"),
          Arguments.of("video/webm", MP4, "MP4 declarado como WebM"));
    }

    @ParameterizedTest(name = "{2} → 415")
    @MethodSource("spoofedFiles")
    @DisplayName("recusa conteúdo que não corresponde ao tipo declarado")
    void rejectsSpoofedContent(String type, byte[] content, String scenario) {
      givenPatientAccessible();
      MultipartFile file = new MockMultipartFile("file", "arquivo", type, content);

      assertStatus(
          () -> service.upload(PATIENT, file, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      verifyNothingStored();
    }

    // Arquivo menor que a própria assinatura: o validador não pode ler além do fim nem aceitar
    // por "não ter como comparar".
    static Stream<Arguments> truncatedFiles() {
      return Stream.of(
          Arguments.of("application/pdf", bytes('%', 'P'), "PDF com 2 bytes"),
          Arguments.of("image/webp", bytes('R', 'I', 'F', 'F', 0, 0, 0, 0), "WebP sem o 'WEBP'"),
          Arguments.of("video/mp4", bytes(0, 0, 0, 0x18, 'f', 't'), "MP4 com 'ftyp' incompleto"));
    }

    @ParameterizedTest(name = "{2} → 415")
    @MethodSource("truncatedFiles")
    @DisplayName("recusa arquivo menor que a assinatura do tipo")
    void rejectsTruncatedSignatures(String type, byte[] content, String scenario) {
      givenPatientAccessible();
      MultipartFile file = new MockMultipartFile("file", "arquivo", type, content);

      assertStatus(
          () -> service.upload(PATIENT, file, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
      verifyNothingStored();
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Análise de valor-limite dos tetos de tamanho: exatamente no teto passa, um byte acima não.
  // Documento/imagem: 10 MB. Vídeo: 100 MB. Vazio é erro de requisição.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Limites de tamanho")
  class SizeLimits {

    @Test
    @DisplayName("documento com exatamente 10 MB é aceito")
    void acceptsDocumentAtTheLimit() {
      givenValidUpload();
      byte[] content = Arrays.copyOf(PDF, (int) (10 * MB));

      service.upload(
          PATIENT, new MockMultipartFile("file", "a.pdf", "application/pdf", content), UPLOADER);

      assertThat(storedBytes(".pdf", "application/pdf")).hasSize(content.length);
    }

    @Test
    @DisplayName("documento com 10 MB + 1 byte é recusado (413)")
    void rejectsDocumentOneByteOverTheLimit() {
      givenPatientAccessible();
      byte[] content = Arrays.copyOf(PNG, (int) (10 * MB) + 1);
      MultipartFile file = new MockMultipartFile("file", "a.png", "image/png", content);

      assertStatus(() -> service.upload(PATIENT, file, UPLOADER), HttpStatus.CONTENT_TOO_LARGE);
      verifyNothingStored();
    }

    @Test
    @DisplayName("vídeo acima do teto de documento (10 MB + 1) é aceito: o teto do vídeo é outro")
    void acceptsVideoAboveTheDocumentLimit() {
      givenValidUpload();
      byte[] content = Arrays.copyOf(MP4, (int) (10 * MB) + 1);

      service.upload(
          PATIENT, new MockMultipartFile("file", "v.mp4", "video/mp4", content), UPLOADER);

      assertThat(storedBytes(".mp4", "video/mp4")).hasSize(content.length);
    }

    // 100 MB reais não cabem num teste rápido: um dublê declara o tamanho e entrega só o
    // cabeçalho — basta para provar que o limite inclusivo passa e o stream segue ao storage.
    @Test
    @DisplayName("vídeo com exatamente 100 MB é aceito e vai em stream com o tamanho declarado")
    void acceptsVideoAtTheLimit() throws IOException {
      givenValidUpload();
      MultipartFile video = videoOfSize(100 * MB);

      service.upload(PATIENT, video, UPLOADER);

      verify(storage).put(anyString(), any(InputStream.class), eq(100 * MB), eq("video/mp4"));
    }

    @Test
    @DisplayName("vídeo com 100 MB + 1 byte é recusado (413) sem sequer ler o conteúdo")
    void rejectsVideoOverTheLimitWithoutReadingIt() throws IOException {
      givenPatientAccessible();
      MultipartFile video = mock(MultipartFile.class);
      when(video.getContentType()).thenReturn("video/mp4");
      when(video.getSize()).thenReturn(100 * MB + 1);

      assertStatus(() -> service.upload(PATIENT, video, UPLOADER), HttpStatus.CONTENT_TOO_LARGE);
      verify(video, never()).getInputStream();
      verifyNothingStored();
    }

    @Test
    @DisplayName("arquivo vazio é recusado (400)")
    void rejectsEmptyFile() {
      givenPatientAccessible();
      MultipartFile empty = new MockMultipartFile("file", "x.pdf", "application/pdf", new byte[0]);

      assertStatus(() -> service.upload(PATIENT, empty, UPLOADER), HttpStatus.BAD_REQUEST);
      verifyNothingStored();
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Sanitização do nome exibido: diretórios (Unix e Windows) são descartados — path traversal não
  // sobrevive —, nome ausente vira "anexo" e nomes enormes são cortados preservando a extensão.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Nome do arquivo")
  class FileNameSanitization {

    @ParameterizedTest(name = "\"{0}\" → \"{1}\"")
    @CsvSource(
        delimiter = '|',
        value = {
          "laudo.pdf                | laudo.pdf",
          "../../etc/passwd         | passwd",
          "pasta/sub/exame.pdf      | exame.pdf",
          "C:\\Users\\ana\\laudo.pdf | laudo.pdf",
          "..\\..\\windows\\win.ini | win.ini"
        })
    @DisplayName("mantém só o nome final, sem diretórios")
    void keepsOnlyTheBaseName(String original, String expected) {
      givenValidUpload();
      MultipartFile file = new MockMultipartFile("file", original, "application/pdf", PDF);

      assertThat(service.upload(PATIENT, file, UPLOADER).fileName()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "nome \"{0}\" → \"anexo\"")
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("nome ausente ou em branco vira \"anexo\"")
    void blankNameFallsBackToDefault(String original) throws IOException {
      givenValidUpload();
      MultipartFile file = mock(MultipartFile.class);
      when(file.getContentType()).thenReturn("application/pdf");
      when(file.getSize()).thenReturn((long) PDF.length);
      when(file.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(PDF));
      when(file.getOriginalFilename()).thenReturn(original);

      assertThat(service.upload(PATIENT, file, UPLOADER).fileName()).isEqualTo("anexo");
    }

    @Test
    @DisplayName("nome com mais de 255 caracteres guarda os 255 finais (a extensão sobrevive)")
    void longNameKeepsTheLast255Characters() {
      givenValidUpload();
      String original = "a".repeat(300) + ".pdf";
      MultipartFile file = new MockMultipartFile("file", original, "application/pdf", PDF);

      String stored = service.upload(PATIENT, file, UPLOADER).fileName();

      assertThat(stored).hasSize(255).endsWith(".pdf");
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Escopo de acesso (P-06): o paciente vem sempre do PatientAccessService (clínica + vínculo do
  // médico). Fora do escopo é 404 em todas as operações, e nada é lido nem gravado.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Escopo de acesso")
  class AccessScope {

    // Simula o PatientAccessService negando (outra clínica ou médico não vinculado).
    private void givenPatientOutOfScope() {
      when(patientAccess.requireAccessible(PATIENT))
          .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Paciente não encontrado."));
    }

    @Test
    @DisplayName("upload em paciente fora do escopo → 404, sem validar nem gravar")
    void uploadOutOfScope() {
      givenPatientOutOfScope();
      MultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", PDF);

      assertStatus(() -> service.upload(PATIENT, file, UPLOADER), HttpStatus.NOT_FOUND);
      verifyNothingStored();
    }

    @Test
    @DisplayName("listar, baixar e excluir em paciente fora do escopo → 404")
    void readAndDeleteOutOfScope() {
      givenPatientOutOfScope();
      UUID attachmentId = UUID.randomUUID();

      assertStatus(() -> service.list(PATIENT), HttpStatus.NOT_FOUND);
      assertStatus(() -> service.download(PATIENT, attachmentId), HttpStatus.NOT_FOUND);
      assertStatus(() -> service.delete(PATIENT, attachmentId), HttpStatus.NOT_FOUND);
      verify(storage, never()).get(anyString());
      verify(storage, never()).delete(anyString());
    }

    @Test
    @DisplayName("anexo que não é do paciente informado → 404 (IDOR por troca de id)")
    void attachmentOfAnotherPatient() {
      givenPatientAccessible();
      UUID foreign = UUID.randomUUID();
      when(attachments.findScoped(PATIENT, foreign)).thenReturn(Optional.empty());

      assertStatus(() -> service.download(PATIENT, foreign), HttpStatus.NOT_FOUND);
      assertStatus(() -> service.delete(PATIENT, foreign), HttpStatus.NOT_FOUND);
      verify(storage, never()).get(anyString());
      verify(storage, never()).delete(anyString());
    }

    @Test
    @DisplayName("upload sem clínica no contexto → 403 (falha fechada, P-07)")
    void uploadWithoutTenant() {
      givenPatientAccessible();
      MultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", PDF);

      assertStatus(() -> service.upload(PATIENT, file, UPLOADER), HttpStatus.FORBIDDEN);
      verifyNothingStored();
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Armazenamento e ciclo de vida: chave fora da raiz web com prefixo da clínica/paciente,
  // gravação em stream, falha de leitura, listagem, download e exclusão.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("Armazenamento e ciclo de vida")
  class StorageLifecycle {

    @Test
    @DisplayName("a chave é clínica/paciente/uuid.extensão — nunca o nome enviado pelo usuário")
    void keyIsBuiltFromIdsNotFromTheUserFileName() {
      UUID clinicId = givenValidUpload();
      MultipartFile file = new MockMultipartFile("file", "../evil.pdf", "application/pdf", PDF);

      service.upload(PATIENT, file, UPLOADER);

      ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
      verify(storage).put(key.capture(), any(InputStream.class), anyLong(), anyString());
      assertThat(key.getValue())
          .matches(clinicId + "/" + PATIENT + "/[0-9a-f-]{36}\\.pdf")
          .doesNotContain("evil");
    }

    @Test
    @DisplayName("grava em stream (sem carregar o arquivo inteiro) com o tamanho exato")
    void storesAsStreamWithExactSize() {
      givenValidUpload();
      MultipartFile file = new MockMultipartFile("file", "a.png", "image/png", PNG);

      service.upload(PATIENT, file, UPLOADER);

      verify(storage)
          .put(anyString(), any(InputStream.class), eq((long) PNG.length), eq("image/png"));
      verify(storage, never()).put(anyString(), any(byte[].class), anyString());
    }

    @Test
    @DisplayName("falha ao ler o arquivo → 400 e nada é persistido")
    void unreadableFile() throws IOException {
      givenPatientAccessible();
      MultipartFile file = mock(MultipartFile.class);
      when(file.getContentType()).thenReturn("application/pdf");
      when(file.getSize()).thenReturn(1024L);
      when(file.getInputStream()).thenThrow(new IOException("disco indisponível"));

      assertStatus(() -> service.upload(PATIENT, file, UPLOADER), HttpStatus.BAD_REQUEST);
      verifyNothingStored();
      verify(attachments, never()).save(any());
    }

    @Test
    @DisplayName("lista os anexos do paciente com os metadados")
    void listsAttachments() {
      Patient patient = givenPatientAccessible();
      Attachment stored = attachment(patient, "laudo.pdf", "application/pdf", "k1");
      when(attachments.findByPatient(PATIENT)).thenReturn(List.of(stored));

      List<AttachmentResponse> listed = service.list(PATIENT);

      assertThat(listed)
          .singleElement()
          .satisfies(
              a -> {
                assertThat(a.fileName()).isEqualTo("laudo.pdf");
                assertThat(a.contentType()).isEqualTo("application/pdf");
                assertThat(a.sizeBytes()).isEqualTo(PDF.length);
              });
    }

    @Test
    @DisplayName("download devolve o nome original e o objeto do storage")
    void downloadsWithOriginalName() {
      Patient patient = givenPatientAccessible();
      UUID attachmentId = UUID.randomUUID();
      when(attachments.findScoped(PATIENT, attachmentId))
          .thenReturn(Optional.of(attachment(patient, "laudo.pdf", "application/pdf", "k1")));
      ObjectStorage.StoredObject object =
          new ObjectStorage.StoredObject(
              new ByteArrayInputStream(PDF), "application/pdf", PDF.length);
      when(storage.get("k1")).thenReturn(object);

      AttachmentService.Download download = service.download(PATIENT, attachmentId);

      assertThat(download.fileName()).isEqualTo("laudo.pdf");
      assertThat(download.object()).isSameAs(object);
    }

    @Test
    @DisplayName("excluir remove o objeto do storage e o registro do banco")
    void deletesFromStorageAndDatabase() {
      Patient patient = givenPatientAccessible();
      UUID attachmentId = UUID.randomUUID();
      Attachment stored = attachment(patient, "laudo.pdf", "application/pdf", "k1");
      when(attachments.findScoped(PATIENT, attachmentId)).thenReturn(Optional.of(stored));

      service.delete(PATIENT, attachmentId);

      verify(storage).delete("k1");
      verify(attachments).delete(stored);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Utilitários de montagem e verificação.
  // ---------------------------------------------------------------------------------------------

  /** Paciente acessível ao ator atual. */
  private Patient givenPatientAccessible() {
    Patient patient =
        new Patient(new Clinic("Clínica"), "Ana", LocalDate.of(2022, 1, 1), BiologicalSex.FEMALE);
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient);
    return patient;
  }

  /** Cenário feliz completo: paciente acessível, clínica no contexto e persistência ecoando. */
  private UUID givenValidUpload() {
    givenPatientAccessible();
    UUID clinicId = UUID.randomUUID();
    TenantContext.setClinicId(clinicId);
    when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
    when(attachments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    return clinicId;
  }

  /** Vídeo MP4 com tamanho declarado arbitrário; o conteúdo lido é só o cabeçalho. */
  private static MultipartFile videoOfSize(long size) throws IOException {
    MultipartFile video = mock(MultipartFile.class);
    when(video.getContentType()).thenReturn("video/mp4");
    when(video.getSize()).thenReturn(size);
    when(video.getOriginalFilename()).thenReturn("grande.mp4");
    when(video.getInputStream()).thenAnswer(invocation -> new ByteArrayInputStream(MP4));
    return video;
  }

  private static Attachment attachment(Patient patient, String name, String type, String key) {
    return new Attachment(patient.getClinic(), patient, name, type, PDF.length, key, UPLOADER);
  }

  /** Bytes gravados no storage, conferindo a extensão da chave e o tipo informado. */
  private byte[] storedBytes(String extension, String contentType) {
    ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<InputStream> content = ArgumentCaptor.forClass(InputStream.class);
    verify(storage).put(key.capture(), content.capture(), anyLong(), eq(contentType));
    assertThat(key.getValue()).endsWith(extension);
    try {
      return content.getValue().readAllBytes();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }

  private void verifyNothingStored() {
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
    verify(storage, never()).put(anyString(), any(byte[].class), anyString());
  }

  private static void assertStatus(Executable action, HttpStatus expected) {
    assertThatThrownBy(action::execute)
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(expected));
  }

  private static byte[] bytes(int... values) {
    byte[] out = new byte[values.length];
    for (int i = 0; i < values.length; i++) {
      out[i] = (byte) values[i];
    }
    return out;
  }
}
