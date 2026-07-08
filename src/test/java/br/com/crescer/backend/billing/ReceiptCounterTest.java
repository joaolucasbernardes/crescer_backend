package br.com.crescer.backend.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** O contador de recibos por clínica avança em sequência, começando em 1. */
class ReceiptCounterTest {

  @Test
  void numbersAreSequentialStartingAtOne() {
    ReceiptCounter counter = new ReceiptCounter(UUID.randomUUID());

    assertThat(counter.next()).isEqualTo(1L);
    assertThat(counter.next()).isEqualTo(2L);
    assertThat(counter.next()).isEqualTo(3L);
    assertThat(counter.getLastNumber()).isEqualTo(3L);
  }
}
