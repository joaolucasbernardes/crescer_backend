package br.com.crescer.backend.storage;

import java.io.InputStream;

/** Armazenamento de objetos (arquivos) num bucket S3-compatível, fora da raiz web (A05). */
public interface ObjectStorage {

  /** Grava o conteúdo sob a chave dada, com o tipo informado. */
  void put(String key, byte[] content, String contentType);

  /** Recupera o objeto pela chave (conteúdo + metadados), para download. */
  StoredObject get(String key);

  /** Remove o objeto pela chave. */
  void delete(String key);

  /** Conteúdo de um objeto recuperado do storage, com seus metadados. */
  record StoredObject(InputStream content, String contentType, long size) {}
}
