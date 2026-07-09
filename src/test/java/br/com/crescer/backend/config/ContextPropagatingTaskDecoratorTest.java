package br.com.crescer.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.crescer.backend.tenant.TenantContext;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

/**
 * O decorator precisa levar a clínica atual e o MDC para dentro da tarefa (senão o filtro de tenant
 * deixaria de escopar a consulta — P-06) e limpar a thread ao fim, já que o pool a reutiliza.
 */
class ContextPropagatingTaskDecoratorTest {

  private final ContextPropagatingTaskDecorator decorator = new ContextPropagatingTaskDecorator();

  @AfterEach
  void clear() {
    TenantContext.clear();
    MDC.clear();
  }

  @Test
  void propagatesClinicAndMdcIntoTheTaskThenClears() {
    UUID clinic = UUID.randomUUID();
    TenantContext.setClinicId(clinic);
    MDC.put("requestId", "req-123");

    AtomicReference<UUID> seenClinic = new AtomicReference<>();
    AtomicReference<String> seenRequestId = new AtomicReference<>();
    Runnable decorated =
        decorator.decorate(
            () -> {
              seenClinic.set(TenantContext.getClinicId());
              seenRequestId.set(MDC.get("requestId"));
            });

    // Simula a entrega a uma thread limpa do pool: o contexto foi capturado na decoração acima.
    TenantContext.clear();
    MDC.clear();

    decorated.run();

    // O contexto da requisição chegou dentro da tarefa...
    assertThat(seenClinic.get()).isEqualTo(clinic);
    assertThat(seenRequestId.get()).isEqualTo("req-123");
    // ...e a thread ficou limpa depois (não vaza para a próxima tarefa do pool).
    assertThat(TenantContext.getClinicId()).isNull();
    assertThat(MDC.get("requestId")).isNull();
  }
}
