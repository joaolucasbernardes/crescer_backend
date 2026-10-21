package br.com.crescer.backend.storage;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/** Armazenamento de objetos (arquivos) num bucket S3-compatível, fora da raiz web (A05). */
public interface ObjectStorage {

  /** Grava o conteúdo sob a chave dada, com o tipo informado. */
  void put(String key, byte[] content, String contentType);

  /**
   * Grava a partir de um stream de tamanho conhecido, sem carregar o arquivo inteiro na memória
   * (vídeos de até 100 MB). Implementações reais devem sobrescrever; o padrão só lê tudo.
   */
  default void put(String key, InputStream content, long size, String contentType) {
    try {
      put(key, content.readAllBytes(), contentType);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Recupera o objeto pela chave (conteúdo + metadados), para download. */
  StoredObject get(String key);

  /** Remove o objeto pela chave. */
  void delete(String key);

  /** Conteúdo de um objeto recuperado do storage, com seus metadados. */
  record StoredObject(InputStream content, String contentType, long size) {}
}
