package br.com.crescer.backend.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.message.dto.MessageResponse;
import br.com.crescer.backend.patient.BiologicalSex;
import br.com.crescer.backend.patient.Patient;
import br.com.crescer.backend.patient.PatientAccessService;
import br.com.crescer.backend.storage.ObjectStorage;
import br.com.crescer.backend.telemedicine.TelemedicineSession;
import br.com.crescer.backend.telemedicine.TelemedicineSessionRepository;
import br.com.crescer.backend.tenant.TenantContext;
import br.com.crescer.backend.user.Role;
import br.com.crescer.backend.user.User;
import br.com.crescer.backend.user.UserRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
 * Envio de imagem no chat clínico (A05): só passam PNG/JPEG cujo conteúdo real bate com o tipo
 * declarado; o binário só vai ao storage quando válido.
 */
@ExtendWith(MockitoExtension.class)
class MessageServiceTest {

  @Mock private MessageRepository messages;
  @Mock private PatientAccessService patientAccess;
  @Mock private ClinicRepository clinics;
  @Mock private UserRepository users;
  @Mock private ObjectStorage storage;
  @Mock private TelemedicineSessionRepository sessions;
  @InjectMocks private MessageService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID AUTHOR = UUID.randomUUID();
  private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A};

  @AfterEach
  void clearTenant() {
    TenantContext.clear();
  }

  private void givenPatientExists() {
    Patient patient =
        new Patient(new Clinic("Clínica"), "Ana", LocalDate.of(2022, 1, 1), BiologicalSex.FEMALE);
    when(patientAccess.requireAccessible(PATIENT)).thenReturn(patient);
  }

  @Test
  void rejectsEmptyImage() {
    givenPatientExists();
    MultipartFile empty = new MockMultipartFile("file", "x.png", "image/png", new byte[0]);

    assertStatus(() -> service.postImage(PATIENT, empty, null, AUTHOR), HttpStatus.BAD_REQUEST);
    verify(storage, never()).put(anyString(), any(), anyString());
  }

  @Test
  void rejectsDisallowedContentType() {
    givenPatientExists();
    MultipartFile pdf =
        new MockMultipartFile("file", "x.pdf", "application/pdf", "%PDF-1.4".getBytes());

    assertStatus(
        () -> service.postImage(PATIENT, pdf, null, AUTHOR), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(), anyString());
  }

  @Test
  void rejectsWhenContentDoesNotMatchDeclaredType() {
    givenPatientExists();
    // Declara PNG, mas o conteúdo não começa com a assinatura PNG: deve ser recusado (tipo real).
    MultipartFile fake =
        new MockMultipartFile("file", "x.png", "image/png", "not a png".getBytes());

    assertStatus(
        () -> service.postImage(PATIENT, fake, null, AUTHOR), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    verify(storage, never()).put(anyString(), any(), anyString());
  }

  @Test
  void storesValidImageWithCaption() {
    givenPatientExists();
    TenantContext.setClinicId(UUID.randomUUID());
    when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
    when(users.getReferenceById(any()))
        .thenReturn(
            new User(
                new Clinic("Clínica"),
                "Dra. Marta",
                "marta@clinica.com",
                "hash",
                Set.of(Role.MEDICO)));
    when(messages.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    MultipartFile png = new MockMultipartFile("file", "foto.png", "image/png", PNG_MAGIC);

    MessageResponse response = service.postImage(PATIENT, png, "olha a lesão", AUTHOR);

    assertThat(response.hasImage()).isTrue();
    assertThat(response.imageContentType()).isEqualTo("image/png");
    assertThat(response.imageSizeBytes()).isEqualTo((long) PNG_MAGIC.length);
    assertThat(response.content()).isEqualTo("olha a lesão");
    verify(storage).put(anyString(), eq(PNG_MAGIC), eq("image/png"));
  }

  @Test
  void tagsMessageWithLiveTelemedicineSession() {
    givenPatientExists();
    TenantContext.setClinicId(UUID.randomUUID());
    when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
    when(users.getReferenceById(any()))
        .thenReturn(
            new User(
                new Clinic("Clínica"),
                "Dra. Marta",
                "marta@clinica.com",
                "hash",
                Set.of(Role.MEDICO)));
    TelemedicineSession live = mock(TelemedicineSession.class);
    when(sessions.findLiveByPatient(PATIENT)).thenReturn(Optional.of(live));
    when(messages.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    service.post(PATIENT, "estou vendo aqui", AUTHOR);

    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(messages).save(captor.capture());
    assertThat(captor.getValue().getTelemedicineSession()).isSameAs(live);
  }

  @Test
  void doesNotTagMessageWithoutLiveSession() {
    givenPatientExists();
    TenantContext.setClinicId(UUID.randomUUID());
    when(clinics.getReferenceById(any())).thenReturn(new Clinic("Clínica"));
    when(users.getReferenceById(any()))
        .thenReturn(
            new User(
                new Clinic("Clínica"),
                "Dra. Marta",
                "marta@clinica.com",
                "hash",
                Set.of(Role.MEDICO)));
    when(sessions.findLiveByPatient(PATIENT)).thenReturn(Optional.empty());
    when(messages.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

    service.post(PATIENT, "mensagem fora da chamada", AUTHOR);

    ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
    verify(messages).save(captor.capture());
    assertThat(captor.getValue().getTelemedicineSession()).isNull();
  }

  // Exportar o prontuário (RN-17) lê a conversa inteira, mas não é a equipe abrindo o chat: não
  // pode marcar nada como lido — e, rodando numa transação somente leitura, nem conseguiria.
  @Test
  void historyReadsTheThreadWithoutMarkingItRead() {
    givenPatientExists();
    when(messages.findThreadByPatient(PATIENT)).thenReturn(List.of());

    assertThat(service.history(PATIENT)).isEmpty();
    verify(messages, never()).markGuardianMessagesReadByClinic(any(), any());
  }

  // Abrir a conversa na tela, ao contrário, é leitura de fato e emite o recibo.
  @Test
  void listMarksGuardianMessagesRead() {
    givenPatientExists();

    service.list(PATIENT);

    verify(messages).markGuardianMessagesReadByClinic(eq(PATIENT), any());
  }

  private static void assertStatus(Runnable action, HttpStatus expected) {
    assertThatThrownBy(action::run)
        .isInstanceOf(ResponseStatusException.class)
        .satisfies(
            e -> assertThat(((ResponseStatusException) e).getStatusCode()).isEqualTo(expected));
  }
}
