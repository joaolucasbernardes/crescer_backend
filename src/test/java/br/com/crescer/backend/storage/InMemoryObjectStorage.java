package br.com.crescer.backend.storage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Storage em memória para testes de integração: guarda os bytes de verdade (o download devolve o
 * que foi enviado) sem depender do RustFS. Registrado como bean primário via {@link Config}.
 */
public final class InMemoryObjectStorage implements ObjectStorage {

  private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
  private final Map<String, String> types = new ConcurrentHashMap<>();

  @Override
  public void put(String key, byte[] content, String contentType) {
    objects.put(key, content.clone());
    types.put(key, contentType);
  }

  @Override
  public void put(String key, InputStream content, long size, String contentType) {
    try {
      put(key, content.readAllBytes(), contentType);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public StoredObject get(String key) {
    byte[] bytes = objects.get(key);
    return new StoredObject(new ByteArrayInputStream(bytes), types.get(key), bytes.length);
  }

  @Override
  public void delete(String key) {
    objects.remove(key);
    types.remove(key);
  }

  public int size() {
    return objects.size();
  }

  public void clear() {
    objects.clear();
    types.clear();
  }

  /** Troca o storage real por este no contexto do teste. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {
    @Bean
    @Primary
    InMemoryObjectStorage inMemoryObjectStorage() {
      return new InMemoryObjectStorage();
    }
  }
}
