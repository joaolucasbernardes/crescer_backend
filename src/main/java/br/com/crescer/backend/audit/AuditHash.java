package br.com.crescer.backend.audit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.StringJoiner;

/**
 * Encadeamento por hash do log de auditoria (A08). Cada entrada é {@code SHA-256(prev_hash ||
 * campos)}; assim, qualquer alteração retroativa quebra a cadeia e fica detectável.
 */
public final class AuditHash {

  /** Hash inicial da cadeia (gênese), antes de qualquer entrada. */
  public static final String GENESIS = "0".repeat(64);

  private AuditHash() {}

  public static String compute(String prevHash, AuditEntry entry) {
    // Campos unidos por separador fixo; nulos viram vazio para manter o cálculo determinístico.
    StringJoiner canonical = new StringJoiner("|");
    canonical
        .add(prevHash)
        .add(value(entry.occurredAt()))
        .add(value(entry.actorUserId()))
        .add(value(entry.actorEmail()))
        .add(value(entry.clinicId()))
        .add(value(entry.action()))
        .add(value(entry.httpMethod()))
        .add(value(entry.path()))
        .add(value(entry.statusCode()))
        .add(value(entry.ip()));
    return sha256Hex(canonical.toString());
  }

  private static String value(Object field) {
    return field == null ? "" : field.toString();
  }

  private static String sha256Hex(String data) {
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
      StringBuilder hex = new StringBuilder(digest.length * 2);
      for (byte b : digest) {
        hex.append(Character.forDigit((b >> 4) & 0xf, 16)).append(Character.forDigit(b & 0xf, 16));
      }
      return hex.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 indisponível para o hash de auditoria", e);
    }
  }
}
