package br.com.crescer.backend.security;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/**
 * Caminho real de produção: o Nginx termina o TLS e repassa em HTTP com X-Forwarded-Proto. Sobe o
 * Tomcat de verdade (o MockMvc não passa pelo RemoteIpValve) e a requisição sai de 127.0.0.1, que
 * conta como proxy interno confiável.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ForwardedHeadersIT {

  private static final String HSTS = "Strict-Transport-Security";

  private final HttpClient http = HttpClient.newHttpClient();

  @LocalServerPort private int port;

  private HttpResponse<Void> ping(String... headers) throws Exception {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/ping"));
    if (headers.length > 0) {
      request.headers(headers);
    }
    return http.send(request.build(), HttpResponse.BodyHandlers.discarding());
  }

  @Test
  void requisicaoHttpsViaProxyRecebeHsts() throws Exception {
    HttpResponse<Void> response = ping("X-Forwarded-Proto", "https");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().firstValue(HSTS))
        .hasValueSatisfying(value -> assertThat(value).contains("max-age=31536000"));
  }

  @Test
  void requisicaoHttpSemProxyNaoRecebeHsts() throws Exception {
    HttpResponse<Void> response = ping();

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.headers().firstValue(HSTS)).isEmpty();
  }
}
