package br.com.crescer.backend.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

// Teste de unidade do controller: dispensa a cadeia de filtros de segurança (rota pública).
@WebMvcTest(HealthPingController.class)
@AutoConfigureMockMvc(addFilters = false)
class HealthPingControllerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void pingRetornaStatusOk() throws Exception {
    mockMvc
        .perform(get("/api/v1/ping"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.service").value("crescer-backend"))
        .andExpect(jsonPath("$.status").value("ok"));
  }
}
