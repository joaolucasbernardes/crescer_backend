package br.com.crescer.backend.security.mfa;

/**
 * Codificação Base32 (RFC 4648, sem padding) — o formato que os apps autenticadores (Google
 * Authenticator, Authy) usam para o segredo TOTP. Mantido interno para não depender de uma
 * biblioteca externa só por isto (A03).
 */
final class Base32 {

  private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final int BITS_PER_CHAR = 5;
  private static final int BITS_PER_BYTE = 8;
  private static final int ASCII_RANGE = 128;
  private static final int[] DECODE_TABLE = new int[ASCII_RANGE];

  static {
    java.util.Arrays.fill(DECODE_TABLE, -1);
    for (int i = 0; i < ALPHABET.length(); i++) {
      DECODE_TABLE[ALPHABET.charAt(i)] = i;
    }
  }

  private Base32() {}

  static String encode(byte[] data) {
    StringBuilder out = new StringBuilder((data.length * BITS_PER_BYTE + 4) / BITS_PER_CHAR);
    int buffer = 0;
    int bits = 0;
    for (byte b : data) {
      buffer = (buffer << BITS_PER_BYTE) | (b & 0xff);
      bits += BITS_PER_BYTE;
      while (bits >= BITS_PER_CHAR) {
        bits -= BITS_PER_CHAR;
        out.append(ALPHABET.charAt((buffer >> bits) & 0x1f));
      }
    }
    if (bits > 0) {
      out.append(ALPHABET.charAt((buffer << (BITS_PER_CHAR - bits)) & 0x1f));
    }
    return out.toString();
  }

  static byte[] decode(String encoded) {
    String clean = encoded.trim().replace("=", "").toUpperCase(java.util.Locale.ROOT);
    byte[] out = new byte[clean.length() * BITS_PER_CHAR / BITS_PER_BYTE];
    int buffer = 0;
    int bits = 0;
    int index = 0;
    for (int i = 0; i < clean.length(); i++) {
      char c = clean.charAt(i);
      int value = c < ASCII_RANGE ? DECODE_TABLE[c] : -1;
      if (value < 0) {
        throw new IllegalArgumentException("Caractere Base32 inválido");
      }
      buffer = (buffer << BITS_PER_CHAR) | value;
      bits += BITS_PER_CHAR;
      if (bits >= BITS_PER_BYTE) {
        bits -= BITS_PER_BYTE;
        out[index++] = (byte) ((buffer >> bits) & 0xff);
      }
    }
    return out;
  }
}
