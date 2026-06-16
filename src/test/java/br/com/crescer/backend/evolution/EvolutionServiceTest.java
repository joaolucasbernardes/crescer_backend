package br.com.crescer.backend.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.ClinicRepository;
import br.com.crescer.backend.consultation.ConsultationService;
import br.com.crescer.backend.user.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Invariantes de imutabilidade do registro assinado (RN-01/02), verificados na camada de serviço.
 */
@ExtendWith(MockitoExtension.class)
class EvolutionServiceTest {

  @Mock private EvolutionRepository evolutions;
  @Mock private EvolutionAddendumRepository addenda;
  @Mock private ConsultationService consultations;
  @Mock private ClinicRepository clinics;
  @Mock private UserRepository users;
  @InjectMocks private EvolutionService service;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID CONSULTATION = UUID.randomUUID();
  private static final UUID EVOLUTION = UUID.randomUUID();

  private Evolution draft() {
    return new Evolution(null, null, "rascunho");
  }

  private Evolution signed() {
    Evolution evolution = draft();
    evolution.sign(null, Instant.now());
    return evolution;
  }

  @Test
  void rejectsEditingSignedEvolution() {
    when(evolutions.findScoped(CONSULTATION, EVOLUTION)).thenReturn(Optional.of(signed()));

    assertConflict(() -> service.updateDraft(PATIENT, CONSULTATION, EVOLUTION, "nova versão"));
  }

  @Test
  void rejectsSigningTwice() {
    when(evolutions.findScoped(CONSULTATION, EVOLUTION)).thenReturn(Optional.of(signed()));

    assertConflict(() -> service.sign(PATIENT, CONSULTATION, EVOLUTION, UUID.randomUUID()));
  }

  @Test
  void rejectsAddendumOnDraft() {
    when(evolutions.findScoped(CONSULTATION, EVOLUTION)).thenReturn(Optional.of(draft()));

    assertConflict(
        () -> service.addAddendum(PATIENT, CONSULTATION, EVOLUTION, "adendo", UUID.randomUUID()));
  }

  private static void assertConflict(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            ResponseStatusException.class,
            ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
  }
}
