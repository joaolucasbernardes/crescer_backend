package br.com.crescer.backend.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.util.Base64;
import org.junit.jupiter.api.Test;

/**
 * A cifra do Web Push é validada contra o vetor de teste oficial do RFC 8291 (apêndice A): mesmas
 * chaves, mesmo salt, mesma saída byte a byte. Se qualquer passo do HKDF/ECDH/AES-GCM desviar do
 * padrão, o navegador não decifra — e este teste acusa antes.
 */
class WebPushCryptoTest {

  private static final Base64.Decoder B64 = Base64.getUrlDecoder();
  private static final Base64.Encoder B64E = Base64.getUrlEncoder().withoutPadding();

  // Vetor do RFC 8291, apêndice A ("When I grow up, I want to be a watermelon").
  private static final byte[] PLAINTEXT =
      B64.decode("V2hlbiBJIGdyb3cgdXAsIEkgd2FudCB0byBiZSBhIHdhdGVybWVsb24");
  private static final byte[] AS_PUBLIC =
      B64.decode(
          "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8");
  private static final byte[] AS_PRIVATE =
      B64.decode("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw");
  private static final byte[] UA_PUBLIC =
      B64.decode(
          "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
  private static final byte[] SALT = B64.decode("DGv6ra1nlYgDCS1FRnbzlw");
  private static final byte[] AUTH_SECRET = B64.decode("BTBZMqHH6r4Tts7J_aSIgg");
  private static final String EXPECTED_MESSAGE =
      "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS"
          + "6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj"
          + "_Qulcy4a-fN";

  @Test
  void matchesRfc8291TestVector() throws Exception {
    KeyPair asKeys =
        new KeyPair(
            WebPushCrypto.decodePublicKey(AS_PUBLIC), WebPushCrypto.decodePrivateKey(AS_PRIVATE));

    byte[] message = WebPushCrypto.encrypt(PLAINTEXT, UA_PUBLIC, AUTH_SECRET, asKeys, SALT);

    assertThat(B64E.encodeToString(message)).isEqualTo(EXPECTED_MESSAGE);
  }

  @Test
  void randomizedEncryptionProducesWellFormedRecord() throws Exception {
    KeyPair uaKeys = WebPushCrypto.generateKeyPair();
    byte[] uaPublic = WebPushCrypto.encodePublicKey((ECPublicKey) uaKeys.getPublic());
    byte[] plaintext = "Lembrete de consulta".getBytes(StandardCharsets.UTF_8);

    byte[] message = WebPushCrypto.encrypt(plaintext, uaPublic, new byte[16]);

    ByteBuffer buffer = ByteBuffer.wrap(message);
    buffer.position(16); // salt aleatório
    assertThat(buffer.getInt()).isEqualTo(4096); // rs
    assertThat(buffer.get()).isEqualTo((byte) 65); // idlen
    assertThat(buffer.get()).isEqualTo((byte) 0x04); // chave efêmera não comprimida
    // cabeçalho (86) + conteúdo + delimitador (1) + tag GCM (16)
    assertThat(message.length).isEqualTo(86 + plaintext.length + 17);
  }

  @Test
  void publicKeyEncodingRoundTrips() throws Exception {
    ECPublicKey key = (ECPublicKey) WebPushCrypto.generateKeyPair().getPublic();

    ECPublicKey decoded = WebPushCrypto.decodePublicKey(WebPushCrypto.encodePublicKey(key));

    assertThat(decoded.getW()).isEqualTo(key.getW());
  }

  @Test
  void rejectsPublicKeyWithoutUncompressedPrefix() {
    byte[] invalid = new byte[65]; // primeiro byte 0x00, não 0x04

    assertThatIllegalArgumentException().isThrownBy(() -> WebPushCrypto.decodePublicKey(invalid));
  }

  @Test
  void rejectsPrivateKeyWithWrongLength() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> WebPushCrypto.decodePrivateKey(new byte[31]));
  }

  @Test
  void rejectsAuthSecretWithWrongLength() throws Exception {
    KeyPair uaKeys = WebPushCrypto.generateKeyPair();
    byte[] uaPublic = WebPushCrypto.encodePublicKey((ECPublicKey) uaKeys.getPublic());

    assertThatIllegalArgumentException()
        .isThrownBy(() -> WebPushCrypto.encrypt(new byte[4], uaPublic, new byte[8]));
  }

  @Test
  void rejectsOversizedPlaintext() throws Exception {
    KeyPair uaKeys = WebPushCrypto.generateKeyPair();
    byte[] uaPublic = WebPushCrypto.encodePublicKey((ECPublicKey) uaKeys.getPublic());

    assertThatIllegalArgumentException()
        .isThrownBy(() -> WebPushCrypto.encrypt(new byte[4096], uaPublic, new byte[16]));
  }

  @Test
  void rejectsSaltWithWrongLength() throws Exception {
    KeyPair uaKeys = WebPushCrypto.generateKeyPair();
    byte[] uaPublic = WebPushCrypto.encodePublicKey((ECPublicKey) uaKeys.getPublic());
    KeyPair asKeys = WebPushCrypto.generateKeyPair();

    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> WebPushCrypto.encrypt(new byte[4], uaPublic, new byte[16], asKeys, new byte[8]));
  }
}
