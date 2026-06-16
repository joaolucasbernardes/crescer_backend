package br.com.crescer.backend.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TenantContextTest {

  @AfterEach
  void cleanUp() {
    TenantContext.clear();
  }

  @Test
  void storesAndReturnsClinicId() {
    UUID clinicId = UUID.randomUUID();
    TenantContext.setClinicId(clinicId);

    assertThat(TenantContext.getClinicId()).isEqualTo(clinicId);
  }

  @Test
  void clearRemovesClinicId() {
    TenantContext.setClinicId(UUID.randomUUID());
    TenantContext.clear();

    assertThat(TenantContext.getClinicId()).isNull();
  }

  @Test
  void isIsolatedAcrossThreads() throws InterruptedException {
    TenantContext.setClinicId(UUID.randomUUID());

    AtomicReference<UUID> seenByOtherThread = new AtomicReference<>(UUID.randomUUID());
    Thread other = new Thread(() -> seenByOtherThread.set(TenantContext.getClinicId()));
    other.start();
    other.join();

    // Outra thread não enxerga o tenant desta — ThreadLocal evita vazamento entre requisições.
    assertThat(seenByOtherThread.get()).isNull();
  }
}
