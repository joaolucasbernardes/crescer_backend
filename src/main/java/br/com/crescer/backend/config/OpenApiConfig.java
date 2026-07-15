package br.com.crescer.backend.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Metadados do OpenAPI (título, versão e o esquema Bearer/JWT, para o "Authorize" do Swagger UI
 * funcionar). A exposição da doc é controlada por {@code springdoc.api-docs.enabled} — desligada
 * por padrão; este bean só descreve o contrato.
 */
@Configuration
public class OpenApiConfig {

  private static final String BEARER_SCHEME = "bearerAuth";

  @Bean
  public OpenAPI crescerOpenApi() {
    SecurityScheme bearer =
        new SecurityScheme()
            .type(SecurityScheme.Type.HTTP)
            .scheme("bearer")
            .bearerFormat("JWT")
            .description("Token de acesso obtido em /api/v1/auth/login (ou /guardian/auth/login).");
    return new OpenAPI()
        .info(
            new Info()
                .title("Crescer API")
                .version("v1")
                .description(
                    "API do sistema de gestão clínica para pediatras. Autenticação por JWT;"
                        + " endpoints clínicos exigem papel e vínculo com o paciente."))
        .components(new Components().addSecuritySchemes(BEARER_SCHEME, bearer))
        .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
  }
}
