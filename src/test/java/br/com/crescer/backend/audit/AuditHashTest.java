package br.com.crescer.backend.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditHashTest {

  private static final Instant WHEN = Instant.parse("2026-06-16T12:00:00Z");

  private static AuditEntry sample() {
    return new AuditEntry(
        WHEN,
        UUID.fromString("00000000-0000-0000-0000-000000000001"),
        "medico@crescer.local",
        UUID.fromString("00000000-0000-0000-0000-0000000000aa"),
        "ACCESS",
        "GET",
        "/api/v1/patients/1",
        200,
        "10.0.0.1");
  }

  @Test
  void genesisHasSha256Width() {
    assertThat(AuditHash.GENESIS).hasSize(64).containsOnlyDigits();
  }

  @Test
  void producesDeterministicSha256Hex() {
    String first = AuditHash.compute(AuditHash.GENESIS, sample());
    String second = AuditHash.compute(AuditHash.GENESIS, sample());

    assertThat(first).isEqualTo(second).hasSize(64).matches("[0-9a-f]{64}");
  }

  @Test
  void hashChangesWhenPreviousHashChanges() {
    String fromGenesis = AuditHash.compute(AuditHash.GENESIS, sample());
    String fromOther = AuditHash.compute("a".repeat(64), sample());

    assertThat(fromGenesis).isNotEqualTo(fromOther);
  }

  @Test
  void hashChangesWhenAnyFieldChanges() {
    String original = AuditHash.compute(AuditHash.GENESIS, sample());

    AuditEntry tampered =
        new AuditEntry(
            WHEN,
            sample().actorUserId(),
            sample().actorEmail(),
            sample().clinicId(),
            "ACCESS",
            "DELETE", // método alterado
            sample().path(),
            200,
            sample().ip());

    assertThat(AuditHash.compute(AuditHash.GENESIS, tampered)).isNotEqualTo(original);
  }

  @Test
  void handlesNullActorWithoutFailing() {
    AuditEntry anonymous =
        new AuditEntry(WHEN, null, null, null, "ACCESS", "POST", "/api/v1/auth/login", 401, "ip");

    assertThat(AuditHash.compute(AuditHash.GENESIS, anonymous)).hasSize(64);
  }
}
