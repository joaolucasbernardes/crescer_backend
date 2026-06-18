package br.com.crescer.backend.attachment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
    verify(storage, never()).put(anyString(), any(), anyString());
  }

  @Test
  void rejectsDisallowedContentType() {
    givenPatientExists();
    MultipartFile txt = new MockMultipartFile("file", "x.txt", "text/plain", "oi".getBytes());

    assertStatus(() -> service.upload(PATIENT, txt, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(), anyString());
  }

  @Test
  void rejectsWhenContentDoesNotMatchDeclaredType() {
    givenPatientExists();
    // Declara PDF, mas o conteúdo não começa com %PDF: deve ser recusado (tipo real).
    MultipartFile fake =
        new MockMultipartFile("file", "x.pdf", "application/pdf", "not a pdf".getBytes());

    assertStatus(() -> service.upload(PATIENT, fake, UPLOADER), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(), anyString());
  }

  @Test
  void storesValidFile() {
    givenPatientExists();
    TenantContext.setClinicId(UUID.randomUUID());
    when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
    when(attachments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    MultipartFile png = new MockMultipartFile("file", "exame.png", "image/png", PNG_MAGIC);

    AttachmentResponse response = service.upload(PATIENT, png, UPLOADER);

    assertThat(response.fileName()).isEqualTo("exame.png");
    assertThat(response.contentType()).isEqualTo("image/png");
    assertThat(response.sizeBytes()).isEqualTo(PNG_MAGIC.length);
    verify(storage).put(anyString(), eq(PNG_MAGIC), eq("image/png"));
  }

  private static void assertStatus(Runnable action, HttpStatus expected) {
    assertThatThrownBy(action::run)
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(expected));
  }
}
