package br.com.crescer.backend.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.crescer.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Garante os controles de borda HTTP (A02 / 7.2): cabeçalhos de segurança em toda resposta e CORS
 * liberado apenas para origens conhecidas. Roda no CI (contexto completo com Postgres real).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityHeadersIT {

  @Autowired private MockMvc mockMvc;

  @Test
  void respostasTrazemOsCabecalhosDeSeguranca() throws Exception {
    // HTTPS: o HSTS só é enviado em conexão segura (RFC 6797); via proxy, ver ForwardedHeadersIT.
    mockMvc
        .perform(get("/api/v1/ping").secure(true))
        .andExpect(status().isOk())
        .andExpect(
            header()
                .string(
                    "Content-Security-Policy",
                    "default-src 'none'; frame-ancestors 'none'; base-uri 'none'"))
        .andExpect(header().string("X-Frame-Options", "DENY"))
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(header().string("Referrer-Policy", "no-referrer"))
        .andExpect(header().exists("Strict-Transport-Security"))
        .andExpect(header().exists("Permissions-Policy"));
  }

  @Test
  void preflightCorsLiberaOrigemConhecida() throws Exception {
    mockMvc
        .perform(
            options("/api/v1/patients")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(status().isOk())
        .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
  }

  @Test
  void preflightCorsNegaOrigemDesconhecida() throws Exception {
    mockMvc
        .perform(
            options("/api/v1/patients")
                .header("Origin", "https://atacante.example")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(status().isForbidden());
  }
}
