package br.com.crescer.backend.push;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Cifra o conteúdo de Web Push (RFC 8291, {@code aes128gcm}) usando só o JCA da plataforma — sem
 * dependência externa (menos superfície de supply chain, A03). O navegador entrega uma chave P-256
 * ({@code p256dh}) e um segredo de autenticação ({@code auth}); daqui sai a mensagem que o serviço
 * de push repassa sem conseguir ler. A implementação é validada contra o vetor de teste oficial do
 * RFC 8291 (apêndice A) na suíte de testes.
 */
public final class WebPushCrypto {

  /** Tamanho de registro fixo do RFC 8291 (uma mensagem = um registro). */
  private static final int RECORD_SIZE = 4096;

  private static final int SALT_LENGTH = 16;
  private static final int AUTH_TAG_LENGTH_BITS = 128;
  private static final int PUBLIC_KEY_LENGTH = 65;
  private static final int PRIVATE_KEY_LENGTH = 32;
  private static final int AUTH_SECRET_LENGTH = 16;

  /** Cabeçalho (86) + delimitador (1) + tag GCM (16) precisam caber no registro. */
  private static final int MAX_PLAINTEXT_LENGTH =
      RECORD_SIZE - SALT_LENGTH - 5 - PUBLIC_KEY_LENGTH - 17;

  // Info strings do HKDF, terminadas em 0x00 (RFC 8188/8291); o 0x01 no fim das duas últimas é o
  // contador do expand de bloco único.
  private static final byte[] KEY_INFO_PREFIX = nullTerminated("WebPush: info");
  private static final byte[] CEK_INFO =
      concat(nullTerminated("Content-Encoding: aes128gcm"), new byte[] {1});
  private static final byte[] NONCE_INFO =
      concat(nullTerminated("Content-Encoding: nonce"), new byte[] {1});

  private static final SecureRandom RANDOM = new SecureRandom();

  private WebPushCrypto() {
    // utilitário estático
  }

  /** Cifra {@code plaintext} para o dispositivo inscrito (chave pública + segredo do navegador). */
  public static byte[] encrypt(byte[] plaintext, byte[] uaPublicKey, byte[] authSecret)
      throws GeneralSecurityException {
    byte[] salt = new byte[SALT_LENGTH];
    RANDOM.nextBytes(salt);
    return encrypt(plaintext, uaPublicKey, authSecret, generateKeyPair(), salt);
  }

  /**
   * Núcleo determinístico da cifra (RFC 8291 §3): ECDH com a chave do navegador, HKDF em dois
   * passos amarrado ao segredo de autenticação e às duas chaves públicas, e AES-128-GCM sobre o
   * conteúdo com o delimitador de último registro. Recebe o par efêmero e o salt para ser testável
   * contra o vetor oficial.
   */
  static byte[] encrypt(
      byte[] plaintext, byte[] uaPublicKey, byte[] authSecret, KeyPair asKeys, byte[] salt)
      throws GeneralSecurityException {
    if (plaintext.length > MAX_PLAINTEXT_LENGTH) {
      throw new IllegalArgumentException("Conteúdo de push acima do limite de um registro.");
    }
    if (authSecret.length != AUTH_SECRET_LENGTH) {
      throw new IllegalArgumentException("Segredo de autenticação inválido.");
    }
    if (salt.length != SALT_LENGTH) {
      throw new IllegalArgumentException("Salt inválido.");
    }
    ECPublicKey uaKey = decodePublicKey(uaPublicKey);
    byte[] asPublicKey = encodePublicKey((ECPublicKey) asKeys.getPublic());

    KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
    agreement.init(asKeys.getPrivate());
    agreement.doPhase(uaKey, true);
    byte[] ecdhSecret = agreement.generateSecret();

    // HKDF (RFC 5869) com HMAC-SHA256; expand de um bloco só, como o RFC 8291 pede.
    byte[] prkKey = hmac(authSecret, ecdhSecret);
    byte[] ikm = hmac(prkKey, concat(KEY_INFO_PREFIX, uaPublicKey, asPublicKey, new byte[] {1}));
    byte[] prk = hmac(salt, ikm);
    byte[] cek = Arrays.copyOf(hmac(prk, CEK_INFO), 16);
    byte[] nonce = Arrays.copyOf(hmac(prk, NONCE_INFO), 12);

    byte[] content = Arrays.copyOf(plaintext, plaintext.length + 1);
    content[plaintext.length] = 0x02; // delimitador de último registro (RFC 8188)

    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(
        Cipher.ENCRYPT_MODE,
        new SecretKeySpec(cek, "AES"),
        new GCMParameterSpec(AUTH_TAG_LENGTH_BITS, nonce));
    byte[] ciphertext = cipher.doFinal(content);

    return ByteBuffer.allocate(SALT_LENGTH + 5 + PUBLIC_KEY_LENGTH + ciphertext.length)
        .put(salt)
        .putInt(RECORD_SIZE)
        .put((byte) PUBLIC_KEY_LENGTH)
        .put(asPublicKey)
        .put(ciphertext)
        .array();
  }

  /** Par efêmero P-256 — um por mensagem, nunca reutilizado. */
  static KeyPair generateKeyPair() throws GeneralSecurityException {
    KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
    generator.initialize(new ECGenParameterSpec("secp256r1"), RANDOM);
    return generator.generateKeyPair();
  }

  /** Ponto não comprimido (0x04 || X || Y) → chave pública JCA. */
  static ECPublicKey decodePublicKey(byte[] uncompressed) throws GeneralSecurityException {
    if (uncompressed.length != PUBLIC_KEY_LENGTH || uncompressed[0] != 0x04) {
      throw new IllegalArgumentException("Chave pública P-256 inválida.");
    }
    BigInteger x = new BigInteger(1, Arrays.copyOfRange(uncompressed, 1, 33));
    BigInteger y = new BigInteger(1, Arrays.copyOfRange(uncompressed, 33, PUBLIC_KEY_LENGTH));
    return (ECPublicKey)
        KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), p256()));
  }

  /** Escalar bruto de 32 bytes → chave privada JCA (usado também pela assinatura VAPID). */
  static ECPrivateKey decodePrivateKey(byte[] scalar) throws GeneralSecurityException {
    if (scalar.length != PRIVATE_KEY_LENGTH) {
      throw new IllegalArgumentException("Chave privada P-256 inválida.");
    }
    return (ECPrivateKey)
        KeyFactory.getInstance("EC")
            .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, scalar), p256()));
  }

  /** Chave pública JCA → ponto não comprimido (0x04 || X || Y). */
  static byte[] encodePublicKey(ECPublicKey key) {
    byte[] encoded = new byte[PUBLIC_KEY_LENGTH];
    encoded[0] = 0x04;
    toFixedLength(key.getW().getAffineX(), encoded, 1);
    toFixedLength(key.getW().getAffineY(), encoded, 33);
    return encoded;
  }

  private static ECParameterSpec p256() throws GeneralSecurityException {
    AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
    parameters.init(new ECGenParameterSpec("secp256r1"));
    return parameters.getParameterSpec(ECParameterSpec.class);
  }

  private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(key, "HmacSHA256"));
    return mac.doFinal(data);
  }

  /** Coordenada como big-endian de exatamente 32 bytes (BigInteger varia o comprimento). */
  private static void toFixedLength(BigInteger value, byte[] target, int offset) {
    byte[] raw = value.toByteArray();
    int start = raw.length > 32 ? raw.length - 32 : 0;
    int length = Math.min(raw.length, 32);
    System.arraycopy(raw, start, target, offset + (32 - length), length);
  }

  private static byte[] concat(byte[]... parts) {
    int total = 0;
    for (byte[] part : parts) {
      total += part.length;
    }
    ByteBuffer buffer = ByteBuffer.allocate(total);
    for (byte[] part : parts) {
      buffer.put(part);
    }
    return buffer.array();
  }

  private static byte[] nullTerminated(String text) {
    byte[] ascii = text.getBytes(StandardCharsets.US_ASCII);
    return Arrays.copyOf(ascii, ascii.length + 1);
  }
}
