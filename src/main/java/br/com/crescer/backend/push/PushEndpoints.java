package br.com.crescer.backend.push;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * Validação do endpoint de inscrição. A URL vem do navegador do usuário e vira destino de
 * requisição de saída do servidor — exatamente o vetor de SSRF (A01). Só aceitamos HTTPS na porta
 * padrão, sem credencial embutida, para hosts de serviços de push conhecidos (host exato ou
 * subdomínio de um item da allowlist).
 */
public final class PushEndpoints {

  private PushEndpoints() {
    // utilitário estático
  }

  public static boolean isAllowed(URI endpoint, List<String> allowedHosts) {
    if (!"https".equalsIgnoreCase(endpoint.getScheme())
        || endpoint.getHost() == null
        || endpoint.getUserInfo() != null
        || endpoint.getPort() != -1) {
      return false;
    }
    String host = endpoint.getHost().toLowerCase(Locale.ROOT);
    return allowedHosts.stream()
        .map(allowed -> allowed.toLowerCase(Locale.ROOT))
        .anyMatch(allowed -> host.equals(allowed) || host.endsWith("." + allowed));
  }
}
