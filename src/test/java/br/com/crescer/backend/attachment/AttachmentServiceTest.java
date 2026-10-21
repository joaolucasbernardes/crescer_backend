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
import br.com.crescer.backend.patient.PatientRepository;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.tenant.TenantContext;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * Validação de upload de anexos (A05): só passam tipos permitidos cujo conteúdo real bate com o
 * tipo declarado; o arquivo só vai ao storage quando válido.
 */
@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

  @Mock private AttachmentRepository attachments;
  @Mock private PatientRepository patients;
  @Mock private ClinicRepository clinics;
  @Mock private ObjectStorage storage;
  @InjectMocks private AttachmentService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID UPLOADER = UUID.randomUUID();
  private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A};
  // Caixa ISO BMFF: tamanho (4 bytes) + "ftyp" + marca "isom".
  private static final byte[] MP4_MAGIC = {0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'i', 's', 'o', 'm'};
  private static final byte[] WEBP_MAGIC = {
    'R', 'I', 'F', 'F', 0x24, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' '
  };
  private static final long MB = 1024L * 1024;

  @AfterEach
  void clearTenant() {
    TenantContext.clear();
  }

  private void givenPatientExists() {
    Patient patient =
        new Patient(new Clinic("Clínica"), "Ana", LocalDate.of(2022, 1, 1), BiologicalSex.FEMALE);
    when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient));
  }

  @Test
  void rejectsEmptyFile() {
    givenPatientExists();
    MultipartFile empty = new MockMultipartFile("file", "x.pdf", "application/pdf", new byte[0]);

    assertStatus(() -> service.upload(PATIENT, empty, UPLOADER), HttpStatus.BAD_REQUEST);
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }

  @Test
  void rejectsDisallowedContentType() {
    givenPatientExists();
    MultipartFile txt = new MockMultipartFile("file", "x.txt", "text/plain", "oi".getBytes());

    assertStatus(() -> service.upload(PATIENT, txt, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }

  @Test
  void rejectsWhenContentDoesNotMatchDeclaredType() {
    givenPatientExists();
    // Declara PDF, mas o conteúdo não começa com %PDF: deve ser recusado (tipo real).
    MultipartFile fake =
        new MockMultipartFile("file", "x.pdf", "application/pdf", "not a pdf".getBytes());

    assertStatus(() -> service.upload(PATIENT, fake, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }

  @Test
  void storesValidFile() {
    givenValidUpload();
    MultipartFile png = new MockMultipartFile("file", "exame.png", "image/png", PNG_MAGIC);

    AttachmentResponse response = service.upload(PATIENT, png, UPLOADER);

    assertThat(response.fileName()).isEqualTo("exame.png");
    assertThat(response.contentType()).isEqualTo("image/png");
    assertThat(response.sizeBytes()).isEqualTo(PNG_MAGIC.length);
    assertThat(storedBytes(".png", "image/png")).isEqualTo(PNG_MAGIC);
  }

  @Test
  void storesVideoAboveTheDocumentLimit() {
    givenValidUpload();
    // 11 MB: acima do teto de documento/imagem, dentro do teto de vídeo.
    byte[] video = Arrays.copyOf(MP4_MAGIC, (int) (11 * MB));
    MultipartFile mp4 = new MockMultipartFile("file", "crise.mp4", "video/mp4", video);

    AttachmentResponse response = service.upload(PATIENT, mp4, UPLOADER);

    assertThat(response.contentType()).isEqualTo("video/mp4");
    assertThat(response.sizeBytes()).isEqualTo(video.length);
    assertThat(storedBytes(".mp4", "video/mp4")).hasSize(video.length);
  }

  @Test
  void storesWebpImage() {
    givenValidUpload();
    MultipartFile webp = new MockMultipartFile("file", "foto.webp", "image/webp", WEBP_MAGIC);

    service.upload(PATIENT, webp, UPLOADER);

    assertThat(storedBytes(".webp", "image/webp")).isEqualTo(WEBP_MAGIC);
  }

  @Test
  void rejectsVideoWithoutContainerSignature() {
    givenPatientExists();
    MultipartFile fake =
        new MockMultipartFile("file", "x.mp4", "video/mp4", "not a video file".getBytes());

    assertStatus(() -> service.upload(PATIENT, fake, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }

  @Test
  void rejectsImageOverTheDocumentLimit() {
    givenPatientExists();
    byte[] big = Arrays.copyOf(PNG_MAGIC, (int) (10 * MB) + 1);
    MultipartFile png = new MockMultipartFile("file", "grande.png", "image/png", big);

    assertStatus(() -> service.upload(PATIENT, png, UPLOADER), HttpStatus.CONTENT_TOO_LARGE);
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }

  @Test
  void rejectsVideoOverTheVideoLimitWithoutReadingIt() throws IOException {
    givenPatientExists();
    MultipartFile huge = mock(MultipartFile.class);
    when(huge.getContentType()).thenReturn("video/mp4");
    when(huge.getSize()).thenReturn(100 * MB + 1);

    assertStatus(() -> service.upload(PATIENT, huge, UPLOADER), HttpStatus.CONTENT_TOO_LARGE);
    verify(huge, never()).getInputStream();
    verify(storage, never()).put(anyString(), any(InputStream.class), anyLong(), anyString());
  }

  private void givenValidUpload() {
    givenPatientExists();
    TenantContext.setClinicId(UUID.randomUUID());
    when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
    when(attachments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
  }

  /** O que foi gravado no storage, conferindo a extensão da chave e o tipo informado. */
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

  private static void assertStatus(Runnable action, HttpStatus expected) {
    assertThatThrownBy(action::run)
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(expected));
  }
}
