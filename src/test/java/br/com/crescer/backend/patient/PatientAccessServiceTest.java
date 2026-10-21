package br.com.crescer.backend.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.crescer.backend.clinic.Clinic;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

/**
 * A regra única de acesso a paciente (P-06), como tabela de decisão papel × vínculo: cada papel
 * consulta o repositório pelo seu próprio escopo — clínica, vínculo de médico ou vínculo de
 * responsável — e qualquer ator fora dessas regras é negado sem nem consultar o banco (P-01). O
 * repositório é um dublê; o que se prova aqui é <b>qual</b> escopo cada ator recebe.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PatientAccessService")
class PatientAccessServiceTest {

  @Mock private PatientRepository patients;
  @InjectMocks private PatientAccessService access;

  private static final UUID PATIENT = UUID.randomUUID();
  private static final UUID ACTOR = UUID.randomUUID();

  private final Patient patient =
      new Patient(new Clinic("Clínica"), "Ana", LocalDate.of(2024, 1, 1), BiologicalSex.FEMALE);

  // O contexto de segurança é estático (ThreadLocal): limpo a cada teste.
  @AfterEach
  void clearSecurity() {
    SecurityContextHolder.clearContext();
  }

  // ---------------------------------------------------------------------------------------------
  // Gestão da clínica: ADMIN e SECRETARIA enxergam a clínica inteira — a busca é só pelo tenant,
  // sem vínculo. Inclui o médico que também é secretária: o papel mais amplo prevalece.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("gestão da clínica")
  class ClinicManagement {

    @ParameterizedTest(name = "{0} → busca pela clínica")
    @ValueSource(strings = {"ADMIN", "SECRETARIA", "MEDICO,SECRETARIA", "MEDICO,ADMIN"})
    void managersSeeTheWholeClinic(String roles) {
      actAs(ACTOR, roles.split(","));
      when(patients.findScopedById(PATIENT)).thenReturn(Optional.of(patient));

      assertThat(access.requireAccessible(PATIENT)).isSameAs(patient);
      verify(patients).findScopedById(PATIENT);
    }

    @Test
    @DisplayName("paciente de outra clínica (tenant filtra) → 404")
    void otherClinicIsNotFound() {
      actAs(ACTOR, "ADMIN");
      when(patients.findScopedById(PATIENT)).thenReturn(Optional.empty());

      assertNotFound(() -> access.requireAccessible(PATIENT));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // MEDICO: a busca leva o id do próprio médico — só acha o paciente vinculado a ele.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("médico")
  class Doctor {

    @Test
    @DisplayName("vinculado → encontra pelo vínculo do próprio médico")
    void linkedDoctorFindsThePatient() {
      actAs(ACTOR, "MEDICO");
      when(patients.findScopedByIdForDoctor(PATIENT, ACTOR)).thenReturn(Optional.of(patient));

      assertThat(access.requireAccessible(PATIENT)).isSameAs(patient);
    }

    @Test
    @DisplayName("sem vínculo → 404 e nunca cai na busca pela clínica inteira")
    void unlinkedDoctorIsNotFound() {
      actAs(ACTOR, "MEDICO");
      when(patients.findScopedByIdForDoctor(PATIENT, ACTOR)).thenReturn(Optional.empty());

      assertNotFound(() -> access.requireAccessible(PATIENT));
      verify(patients, never()).findScopedById(any());
    }
  }

  // ---------------------------------------------------------------------------------------------
  // RESPONSAVEL (app da família): a busca é pelo vínculo da conta com a criança — é o que mantém
  // a caderneta (medidas, vacinas, marcos) funcionando sobre os mesmos serviços do médico.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("responsável")
  class Guardian {

    @Test
    @DisplayName("criança vinculada à conta → encontra")
    void linkedChildIsFound() {
      actAs(ACTOR, "RESPONSAVEL");
      when(patients.findByIdForGuardianAccount(PATIENT, ACTOR)).thenReturn(Optional.of(patient));

      assertThat(access.requireAccessible(PATIENT)).isSameAs(patient);
    }

    @Test
    @DisplayName("criança de outra família → 404")
    void otherFamilyIsNotFound() {
      actAs(ACTOR, "RESPONSAVEL");
      when(patients.findByIdForGuardianAccount(PATIENT, ACTOR)).thenReturn(Optional.empty());

      assertNotFound(() -> access.requireAccessible(PATIENT));
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Negação por padrão (P-01): sem autenticação, sem id no token ou com papel desconhecido, nega
  // sem consultar o banco — não há "busca de cortesia" que um ator inesperado possa aproveitar.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("negação por padrão")
  class DenyByDefault {

    @Test
    @DisplayName("sem autenticação → 404, sem consulta")
    void anonymous() {
      assertNotFound(() -> access.requireAccessible(PATIENT));
      verifyNoInteractions(patients);
    }

    @Test
    @DisplayName("papel sem regra de acesso a paciente → 404, sem consulta")
    void unknownRole() {
      actAs(ACTOR, "AUDITOR");

      assertNotFound(() -> access.requireAccessible(PATIENT));
      verifyNoInteractions(patients);
    }

    @Test
    @DisplayName("autenticado sem papel algum → 404, sem consulta")
    void noRoles() {
      actAs(ACTOR);

      assertNotFound(() -> access.requireAccessible(PATIENT));
      verifyNoInteractions(patients);
    }

    @Test
    @DisplayName("médico sem JWT (sem id) → 404, sem consulta")
    void doctorWithoutId() {
      SecurityContextHolder.getContext()
          .setAuthentication(
              new UsernamePasswordAuthenticationToken(
                  "x", "n/a", List.of(new SimpleGrantedAuthority("ROLE_MEDICO"))));

      assertNotFound(() -> access.requireAccessible(PATIENT));
      verifyNoInteractions(patients);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // canAccess: a mesma regra, em forma de booleano, para quem responde o 404 do próprio recurso.
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("canAccess")
  class CanAccess {

    @Test
    @DisplayName("dentro do escopo → true")
    void inside() {
      actAs(ACTOR, "MEDICO");
      when(patients.findScopedByIdForDoctor(PATIENT, ACTOR)).thenReturn(Optional.of(patient));

      assertThat(access.canAccess(PATIENT)).isTrue();
    }

    @Test
    @DisplayName("fora do escopo → false, sem exceção")
    void outside() {
      actAs(ACTOR, "MEDICO");
      when(patients.findScopedByIdForDoctor(PATIENT, ACTOR)).thenReturn(Optional.empty());

      assertThat(access.canAccess(PATIENT)).isFalse();
    }
  }

  // ---------------------------------------------------------------------------------------------
  // doctorScope: o filtro das listagens que cruzam pacientes. Gestão → sem filtro; médico → o
  // próprio id; sem id no token → 403 (falha fechada, nunca "sem filtro").
  // ---------------------------------------------------------------------------------------------
  @Nested
  @DisplayName("doctorScope")
  class DoctorScope {

    @ParameterizedTest(name = "{0} → sem filtro")
    @ValueSource(strings = {"ADMIN", "SECRETARIA"})
    void managersAreNotFiltered(String role) {
      actAs(ACTOR, role);
      assertThat(access.doctorScope()).isEmpty();
    }

    @Test
    @DisplayName("médico → filtra pelo próprio id")
    void doctorIsFilteredByOwnId() {
      actAs(ACTOR, "MEDICO");
      assertThat(access.doctorScope()).contains(ACTOR);
    }

    @Test
    @DisplayName("sem id no token → 403, nunca a clínica inteira")
    void missingIdIsForbidden() {
      assertThatThrownBy(() -> access.doctorScope())
          .isInstanceOf(ResponseStatusException.class)
          .extracting(e -> ((ResponseStatusException) e).getStatusCode())
          .isEqualTo(HttpStatus.FORBIDDEN);
    }
  }

  /** Autentica a thread como um JWT com o id e os papéis dados (como o filtro de recurso faz). */
  private static void actAs(UUID id, String... roles) {
    Jwt jwt = Jwt.withTokenValue("token").header("alg", "none").subject(id.toString()).build();
    List<SimpleGrantedAuthority> authorities =
        Arrays.stream(roles).map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    SecurityContextHolder.getContext()
        .setAuthentication(new JwtAuthenticationToken(jwt, authorities));
  }

  private static void assertNotFound(Executable call) {
    assertThatThrownBy(call::execute)
        .isInstanceOf(ResponseStatusException.class)
        .extracting(e -> ((ResponseStatusException) e).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
  }
}
