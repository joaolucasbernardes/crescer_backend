package br.com.crescer.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.crescer.backend.TestcontainersConfiguration;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * Autorização vertical (§7.4): a secretaria não acessa conteúdo clínico do paciente (prontuário,
 * alergias/dose, prescrições, crescimento, conteúdo) — deve receber 403. O papel, porém, passa no
 * gate dos endpoints administrativos que ela pode ver (ex.: vacinas). Roda no CI (contexto
 * completo). O {@code jwt()} não passa pelo conversor de {@code roles} da aplicação, então as
 * authorities vão explícitas; e o token precisa do {@code clinic_id}, senão os serviços falham
 * fechado com 403 ("Clínica não identificada") e mascaram o gate de papel.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ClinicalAccessAuthorizationIT {

  @Autowired private MockMvc mockMvc;

  private static final UUID CLINIC = UUID.randomUUID();
  private static final UUID PATIENT = UUID.randomUUID();
  private static final String BASE = "/api/v1/patients/" + PATIENT;

  // Conteúdo clínico que a secretaria não pode ler.
  private static final List<String> CLINICAL_PATHS =
      List.of(
          BASE + "/consultations",
          BASE + "/allergies",
          BASE + "/prescriptions",
          BASE + "/measurements",
          BASE + "/educational-content");

  private static JwtRequestPostProcessor as(String role) {
    Consumer<Jwt.Builder> claims =
        builder ->
            builder
                .subject(UUID.randomUUID().toString())
                .claim("roles", List.of(role))
                .claim("clinic_id", CLINIC.toString());
    return jwt().jwt(claims).authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  /** Passou no gate de papel se a resposta não é 403 (aqui, 404: o paciente não existe). */
  private static ResultMatcher notForbidden() {
    return result ->
        assertThat(result.getResponse().getStatus()).isNotEqualTo(HttpStatus.FORBIDDEN.value());
  }

  @Test
  void secretaryIsForbiddenFromClinicalContent() throws Exception {
    for (String path : CLINICAL_PATHS) {
      mockMvc.perform(get(path).with(as("SECRETARIA"))).andExpect(status().isForbidden());
    }
  }

  @Test
  void doctorPassesTheRoleGateOnClinicalContent() throws Exception {
    for (String path : CLINICAL_PATHS) {
      mockMvc.perform(get(path).with(as("MEDICO"))).andExpect(notForbidden());
    }
  }

  @Test
  void secretaryPassesTheRoleGateOnVaccines() throws Exception {
    // Vacinas é uma aba administrativa liberada à secretaria: o papel passa (não é 403).
    mockMvc.perform(get(BASE + "/vaccines").with(as("SECRETARIA"))).andExpect(notForbidden());
  }
}
