package br.com.crescer.backend.security;

import br.com.crescer.backend.audit.AccessLogFilter;
import br.com.crescer.backend.audit.AuditService;
import br.com.crescer.backend.tenant.TenantContextFilter;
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

/**
 * Configuração de segurança: nega por padrão (P-01), API stateless validando JWT (RS256) e senhas
 * com hash forte. Sem token válido, retorna 401 (resource server).
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

  /** Rotas públicas: autenticação, verificação de saúde e smoke test. */
  private static final String[] PUBLIC_ENDPOINTS = {
    "/api/v1/auth/**", "/actuator/health", "/actuator/health/**", "/actuator/info", "/api/v1/ping"
  };

  @Bean
  public SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      JwtAuthenticationConverter jwtAuthenticationConverter,
      AuditService auditService)
      throws Exception {
    return http
        // API stateless com token no header Authorization: não há sessão/cookie a proteger,
        // então o CSRF clássico não se aplica (ver claude.md 7.2). Suprimido no FindSecBugs.
        .csrf(csrf -> csrf.disable())
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth -> auth.requestMatchers(PUBLIC_ENDPOINTS).permitAll().anyRequest().authenticated())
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
