package br.com.crescer.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Caminho real de produção: o Nginx termina o TLS e repassa em HTTP com X-Forwarded-Proto. Sobe o
 * Tomcat de verdade (o MockMvc não passa pelo RemoteIpValve) e a requisição sai de 127.0.0.1, que
 * conta como proxy interno confiável.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ForwardedHeadersIT {

  private static final String HSTS = "Strict-Transport-Security";

  @Autowired private TestRestTemplate rest;

  @Test
  void requisicaoHttpsViaProxyRecebeHsts() {
    HttpHeaders headers = new HttpHeaders();
    headers.set("X-Forwarded-Proto", "https");

    ResponseEntity<String> response =
        rest.exchange("/api/v1/ping", HttpMethod.GET, new HttpEntity<>(headers), String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getHeaders().getFirst(HSTS)).contains("max-age=31536000");
  }

  @Test
  void requisicaoHttpSemProxyNaoRecebeHsts() {
    ResponseEntity<String> response = rest.getForEntity("/api/v1/ping", String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getHeaders().containsKey(HSTS)).isFalse();
  }
}
