package br.com.crescer.backend.security;

import br.com.crescer.backend.audit.AccessLogFilter;
import br.com.crescer.backend.audit.AuditService;
import br.com.crescer.backend.auth.password.PasswordResetProperties;
import br.com.crescer.backend.tenant.TenantContextFilter;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Configuração de segurança: nega por padrão (P-01), API stateless validando JWT (RS256) e senhas
 * com hash forte. Sem token válido, retorna 401 (resource server).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({CorsProperties.class, PasswordResetProperties.class})
public class SecurityConfig {

  /** Rotas públicas: autenticação (médico e responsável), verificação de saúde e smoke test. */
  private static final String[] PUBLIC_ENDPOINTS = {
    "/api/v1/auth/**",
    "/api/v1/guardian/auth/**",
    "/actuator/health",
    "/actuator/health/**",
    "/actuator/info",
    "/api/v1/ping"
  };

  // A API só devolve JSON; uma CSP restritiva protege as páginas de erro contra injeção.
  private static final String CONTENT_SECURITY_POLICY =
      "default-src 'none'; frame-ancestors 'none'; base-uri 'none'";
  private static final long HSTS_MAX_AGE_SECONDS = 31_536_000L; // 1 ano

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      JwtAuthenticationConverter jwtAuthenticationConverter,
      AuditService auditService,
      CorsConfigurationSource corsConfigurationSource)
      throws Exception {
    return http
        // API stateless com token no header Authorization: não há sessão/cookie a proteger,
        // então o CSRF clássico não se aplica (ver claude.md 7.2). Suprimido no FindSecBugs.
        .csrf(csrf -> csrf.disable())
        .cors(cors -> cors.configurationSource(corsConfigurationSource))
        // Cabeçalhos de segurança (A02): CSP, HSTS, anti-clickjacking, anti-sniff e políticas
        // restritivas de referrer e de recursos do navegador.
        .headers(
            headers ->
                headers
                    .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY))
                    .frameOptions(frame -> frame.deny())
                    .httpStrictTransportSecurity(
                        hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(HSTS_MAX_AGE_SECONDS))
                    .referrerPolicy(ref -> ref.policy(ReferrerPolicy.NO_REFERRER))
                    .permissionsPolicyHeader(
                        permissions ->
                            permissions.policy("geolocation=(), camera=(), microphone=()")))
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(PUBLIC_ENDPOINTS)
                    .permitAll()
                    // Métricas Prometheus: só ADMIN (scraping usa credencial de admin). health/info
                    // seguem públicos para probes; o resto do actuator exige autenticação.
                    .requestMatchers("/actuator/prometheus")
                    .hasRole("ADMIN")
                    .anyRequest()
                    .authenticated())
        .oauth2ResourceServer(
            oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
        .httpBasic(basic -> basic.disable())
        .formLogin(form -> form.disable())
        .logout(logout -> logout.disable())
        // Após a autorização, o ator/tenant do JWT já estão disponíveis: primeiro fixa o tenant
        // (isolamento de dados), depois audita o acesso.
        .addFilterAfter(new TenantContextFilter(), AuthorizationFilter.class)
        .addFilterAfter(new AccessLogFilter(auditService), TenantContextFilter.class)
        .build();
  }

  /**
   * CORS restrito às origens conhecidas (7.2). Como a API usa JWT no header (sem cookie de sessão),
   * não habilitamos credenciais. Lista vazia de origens nega qualquer requisição cruzada. Usa
   * padrões ({@code allowedOriginPatterns}) para admitir curingas de porta/host — útil para o
   * médico e o app da família servidos em portas distintas e acessados por IP de LAN (celular).
   */
  @Bean
  public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOriginPatterns(corsProperties.getAllowedOrigins());
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    config.setExposedHeaders(List.of("Location"));
    config.setAllowCredentials(false);
    config.setMaxAge(3600L);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", config);
    return source;
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
      throws Exception {
    return configuration.getAuthenticationManager();
  }

  /** Codificador delegante (BCrypt por padrão), pronto para migrar hashes no futuro. */
  @Bean
  public PasswordEncoder passwordEncoder() {
    return PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }
}
