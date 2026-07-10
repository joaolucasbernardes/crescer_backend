package br.com.crescer.backend.observability;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.FilterChain;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * O filtro precisa dar um id de correlação à requisição (no MDC e no cabeçalho), reusar o do
 * cliente quando aceitável, saneá-lo contra injeção no log e limpar o MDC ao fim (thread reusada).
 */
class RequestIdFilterTest {

  private final RequestIdFilter filter = new RequestIdFilter();

  @AfterEach
  void clear() {
    MDC.clear();
  }

  @Test
  void putsRequestIdInMdcAndHeaderDuringTheChainThenClears() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> seenInChain = new AtomicReference<>();
    FilterChain chain = (req, res) -> seenInChain.set(MDC.get(RequestIdFilter.MDC_KEY));

    filter.doFilter(request, response, chain);

    assertThat(seenInChain.get()).isNotBlank();
    assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo(seenInChain.get());
    // Limpo depois: não vaza para a próxima requisição servida pela mesma thread.
    assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
  }

  @Test
  void reusesAnAcceptableClientRequestId() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(RequestIdFilter.HEADER, "trace-abc_123");
    AtomicReference<String> seen = new AtomicReference<>();

    filter.doFilter(
        request,
        new MockHttpServletResponse(),
        (req, res) -> seen.set(MDC.get(RequestIdFilter.MDC_KEY)));

    assertThat(seen.get()).isEqualTo("trace-abc_123");
  }

  @Test
  void stripsUnsafeCharactersFromClientRequestId() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    // Tentativa de injeção de linha no log: os caracteres perigosos são removidos.
    request.addHeader(RequestIdFilter.HEADER, "abc\r\nFORGED admin=true");
    AtomicReference<String> seen = new AtomicReference<>();

    filter.doFilter(
        request,
        new MockHttpServletResponse(),
        (req, res) -> seen.set(MDC.get(RequestIdFilter.MDC_KEY)));

    assertThat(seen.get()).isEqualTo("abcFORGEDadmintrue");
  }
}
