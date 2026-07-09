package br.com.crescer.backend.config;

import br.com.crescer.backend.tenant.TenantContext;
import java.util.Map;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Leva o contexto da requisição para dentro da thread do pool. Sem isto, uma tarefa {@code @Async}
 * perderia a clínica atual ({@link TenantContext}) e o filtro de tenant deixaria de escopar as
 * consultas — um vazamento entre clínicas (P-06). Também propaga a autenticação e o MDC (para o log
 * manter a correlação). Como as threads do pool são reusadas, o contexto é sempre limpo ao fim.
 */
public class ContextPropagatingTaskDecorator implements TaskDecorator {

  @Override
  public Runnable decorate(Runnable runnable) {
    UUID clinicId = TenantContext.getClinicId();
    SecurityContext security = SecurityContextHolder.getContext();
    Map<String, String> mdc = MDC.getCopyOfContextMap();

    return () -> {
      try {
        if (clinicId != null) {
          TenantContext.setClinicId(clinicId);
        }
        if (security != null) {
          SecurityContextHolder.setContext(security);
        }
        if (mdc != null) {
          MDC.setContextMap(mdc);
        }
        runnable.run();
      } finally {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
        MDC.clear();
      }
    };
  }
}
